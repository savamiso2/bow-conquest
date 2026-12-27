#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.vsh に、HUD用の合図の色を足したもの（GUIの文字だけ）。
//   rgb (254, G, B)  文字: G / 4 - 40 = 下へずらすpx、B = 色の番号（tint）
//   rgb (253, G, B)  絵: G = 光が走る位置（0〜255、0 は光らない）、B = 色の番号
//   rgb (252, G, B)  見出し（hud/Titles.java）: G = 出た時刻（tick の下8bit）、B = 種類 + 何枚目 * 16 + 2枚組なら 32
// 番号は hud/Hud.java と合わせる。
// 世界の中の文字では、フォント bowheist:beam だけを掴む線（loot/GrabBeams.java）として描く。それ以外はバニラと同じ。
//   不透明度 250 = このフォントの目印。何を描くかは絵の点の色（tools/hud_art.py の beam_font）で決まる。
//   線の1区切り: rgb = 両端の線の向き（6bit × 4）。板の左端と右端が区切りの両端にある。
//   狙いの枠（loot/GrabMarks.java）: rgb = 枠の半分の幅と高さ（1/64 ブロック）、出た時刻（tick の下8bit）。
// 角の番号は絵の角の色から読む（26.3 は頂点の番号が4の倍数から始まるとは限らない）。

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#ifndef IS_SEE_THROUGH
#include <minecraft:globals.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
#endif

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out vec4 bhHud;     // xy = 絵の中の位置 0〜1、z = 光の位置、w = 1 ならHUDの絵
                                         // 線のとき x = 何番目の区切りか、y = 使わない、z = 力、w = 2〜5（2 + 青 1 + 綱引き 2）
                                         // 枠のとき xy = 枠の中心からの位置（ブロック）、z = 出てからの tick、w = 6〜13（6 + 種類 + 掴んだ 4）

const vec2 CORNERS[4] = vec2[4](vec2(0.0, 0.0), vec2(0.0, 1.0), vec2(1.0, 1.0), vec2(1.0, 0.0));

vec3 tint(int i) {
    if (i == 1) return vec3(1.000, 0.843, 0.369);   // 金
    if (i == 2) return vec3(1.000, 0.478, 0.384);   // 警告
    if (i == 3) return vec3(0.482, 0.878, 0.541);   // 開いている
    if (i == 4) return vec3(0.788, 0.776, 0.839);   // 待ち
    if (i == 5) return vec3(0.560, 0.530, 0.500);   // 控えめ
    if (i == 6) return vec3(0.090, 0.063, 0.059);   // 影
    if (i == 7) return vec3(1.000, 0.600, 0.520);   // 赤チーム
    if (i == 8) return vec3(0.580, 0.780, 1.000);   // 青チーム
    return vec3(1.0);
}

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 5) out vec3 bhA;       // 線: 左端の向き。枠: 半分の幅と高さ、見る人からの距離
layout(location = 6) out vec3 bhB;       // 線: 右端の向き
layout(location = 7) out vec3 bhPos;
layout(location = 8) out vec4 bhPart;    // 線: xyz = 右端の点 × w、w = 区切りの中の位置 0〜1
layout(location = 9) out vec3 bhJoint;   // 線: 左端の点 × (1 - w) + 右端の点 × w

const float BEAM_PARTS = 10.0;

vec3 beamDir(int hi, int lo) {
    vec2 e = vec2(float(hi), float(lo)) / 31.5 - 1.0;
    vec3 v = vec3(e, 1.0 - abs(e.x) - abs(e.y));
    if (v.z < 0.0) v.xy = (1.0 - abs(v.yx)) * vec2(v.x < 0.0 ? -1.0 : 1.0, v.y < 0.0 ? -1.0 : 1.0);
    return normalize(v);
}
#endif

#ifdef IS_GUI
// 見出しの動き。at = 絵の真ん中からの位置、戻り値 = ずらすpx
vec2 titleMove(int kind, float age, vec2 at) {
    float in_ = clamp(age / 5.0, 0.0, 1.0), rest = 1.0 - in_;
    if (kind == 1) {                                    // 矢: 左の外から飛んできて字を射抜く
        float go = clamp((age - 4.0) / 5.0, 0.0, 1.0), a = max(0.0, age - 9.0);
        return vec2(-460.0 * (1.0 - go), 0.0) + vec2(4.0, 0.0) * sin(a * 2.6) * exp(-a * 0.35) * step(9.0, age);
    }
    if (kind == 3) {                                    // ダウン: 上から落ちて弾む
        float a = max(0.0, age - 5.0);
        return vec2(0.0, -70.0 * (1.0 - in_ * in_) - 9.0 * abs(sin(a * 0.75)) * exp(-a * 0.32) * step(5.0, age));
    }
    vec2 off = at * (kind == 4 ? 0.7 : 0.9) * rest * rest * rest;      // 大きく出て、縮んで止まる
    if (kind == 0 && age > 9.0) off += vec2(3.0, 1.5) * sin((age - 9.0) * 2.6) * exp(-(age - 9.0) * 0.45);
    if (kind == 5 && age > 5.0) off += vec2(4.0, 2.0) * sin((age - 5.0) * vec2(3.1, 2.3)) * exp(-(age - 5.0) * 0.25);
    return off;
}
#endif

void main() {
    vec3 pos = Position;
    vec4 col = Color;
    ivec4 px = ivec4(round(texelFetch(Sampler0, ivec2(UV0 * vec2(textureSize(Sampler0, 0))), 0) * 255.0));
    vec2 corner = CORNERS[px.b & 3];
    bhHud = vec4(corner, 0.0, 0.0);

#ifdef IS_GUI
    ivec3 c = ivec3(round(Color.rgb * 255.0));
    if (c.r == 254) {
        pos.y += float(c.g / 4 - 40);
        col.rgb = tint(c.b);
    } else if (c.r == 253) {
        bhHud.zw = vec2(float(c.g) / 255.0, 1.0);
        col.rgb = tint(c.b);
    } else if (c.r == 252 && px.a == 1) {
        int kind = c.b & 15;
        float parts = float(1 + (c.b >> 5 & 1)), age = mod(GameTime * 24000.0 - float(c.g), 256.0);
        if (age > 200.0) age = 0.0;                     // サーバーの時計がわずかに進んでいるとき
        vec2 full = vec2((float(c.b >> 4 & 1) + corner.x) / parts, corner.y * float(px.b & 252) / float(px.g));
        pos.xy += titleMove(kind, age, (full - 0.5) * vec2(float(px.r) * parts, float(px.g)));
        bhHud = vec4(full, age, 10.0 + float(kind));
        col.rgb = vec3(1.0);
    }
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    bool beam = (px.r == 251 || px.r == 250) && px.a == 255 && int(round(Color.a * 255.0)) == 250;
    bhA = vec3(0.0);
    bhB = vec3(0.0);
    bhPart = vec4(Position * corner.x, corner.x);
    bhJoint = Position;
    if (beam) {
        ivec3 c = ivec3(round(Color.rgb * 255.0));
        if (px.r == 251) {
            bhA = beamDir(c.r >> 2, (c.r & 3) << 4 | c.g >> 4);
            bhB = beamDir((c.g & 15) << 2 | c.b >> 6, c.b & 63);
            vec3 side = cross(-Position, corner.x > 0.5 ? bhB : bhA);     // Position はカメラからの位置
            float along = (float(px.g >> 4) + corner.x) / BEAM_PARTS, force = float(px.g & 15) / 7.0;
            // 太さの式は text.fsh と同じ。縁が切れないよう、板は少し広くする
            float wide = 1.25 * ((px.b & 8) != 0 ? 0.24 : 0.12 + 0.07 * force) * mix(0.35, 1.0, smoothstep(0.0, 0.35, along));
            pos += side / max(length(side), 1e-4) * wide * (1.0 - 2.0 * corner.y);
            bhHud = vec4(float(px.g >> 4), corner.y, force, 2.0 + float((px.b >> 2) & 3));
        } else {
            vec2 size = vec2(c.rg) / 64.0;
            bhA = vec3(size, length(Position));
            bhHud.xy = (corner * 2.0 - 1.0) * vec2(1.0, -1.0) * (size * 1.5 + 0.12);
            float age = mod(GameTime * 24000.0 - float(c.b), 256.0);
            bhHud.z = age > 200.0 ? 0.0 : age;      // サーバーの時計がわずかに進んでいるとき
            bhHud.w = 6.0 + float(px.g + (px.b & 4));
            pos += vec3(ModelViewMat[0][0], ModelViewMat[1][0], ModelViewMat[2][0]) * bhHud.x + vec3(ModelViewMat[0][1], ModelViewMat[1][1], ModelViewMat[2][1]) * bhHud.y;
            pos *= 0.35;                            // 見え方はそのままで手前に寄せ、物や床に隠れないようにする
        }
    }
    bhPos = pos;
#endif

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = beam ? vec4(1.0) : col * sample_lightmap(Sampler2, UV2);
#else
    vertexColor = col;
#endif
    texCoord0 = UV0;
}
