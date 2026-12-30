#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.vsh に、HUD用の合図の色を足したもの（GUIの文字だけ）。
//   rgb (254, G, B)  文字: G / 4 - 40 = 下へずらすpx、B = 色の番号（tint）
//   rgb (253, G, B)  絵: G = 光が走る位置（0〜255、0 は光らない）、B = 色の番号
//   rgb (252, G, B)  見出し（hud/Titles.java）: G = 出た時刻（tick の下8bit）、B = 種類 + 何枚目 * 16 + 2枚組なら 32
//   rgb (251, G, B)  右上のお知らせ（hud/Feed.java）: G = 出た時刻、B = 色の番号 + 行 * 16
// 番号は hud/Hud.java と合わせる。
// 世界の中の文字では、フォント bowheist:beam だけを掴む線（loot/GrabBeams.java）として描く。それ以外はバニラと同じ。
//   不透明度 250 = このフォントの目印。何を描くかは絵の点の色（tools/hud_art.py の beam_font）で決まる。
//   線の1区切り: rgb = 両端の線の向き（6bit × 4）。板の左端と右端が区切りの両端にある。
//   煙（game/Smoke.java）: rgb = 半径（1/32 ブロック）、形の種、出た時刻。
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
                                         // 煙のとき xy = 中心からの位置（半径 = 1）、z = 出てからの tick + 種 * 256、w = 20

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
    if (i == 9) return vec3(0.071, 0.051, 0.071);   // 黒い板
    if (i == 10) return vec3(0.737, 0.133, 0.173);  // 急ぎの板
    if (i == 11) return vec3(0.910, 0.243, 0.227);  // 赤チームの板の縁
    if (i == 12) return vec3(0.259, 0.518, 0.941);  // 青チームの板の縁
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
    float rest = 1.0 - clamp(age / 5.0, 0.0, 1.0);
    vec2 off = at * (kind == 2 ? 0.7 : 0.5) * rest * rest * rest;       // 大きく出て、縮んで止まる
    off.y += 4.0 * sin(age * 1.1) * exp(-age * 0.28) * step(4.0, age);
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
    } else if (c.r == 251) {
        float age = mod(GameTime * 24000.0 - float(c.g), 256.0);
        if (age > 200.0) age = 0.0;
        float come = 1.0 - clamp(age / 6.0, 0.0, 1.0), go = clamp((age - 94.0) / 6.0, 0.0, 1.0);   // 100 = Feed.LIFE
        pos.x += floor(1.0 / ProjMat[0][0]) + 210.0 * (come * come * come + go * go);               // 真ん中から右端へ
        if (ProjMat[0][0] > 1.0 / 230.0) pos.y += 20.0;         // せまい画面では、真ん中の搬入口の板より下へ
        pos.y += 18.0 * float(c.b >> 4);                       // 18 = 板の高さ 16 + すき間 2
        bhHud.zw = vec2(age < 6.0 || age > 22.0 ? 0.0 : (age - 6.0) / 16.0, 1.0);
        col.rgb = tint(c.b & 15);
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
    bool beam = px.r >= 249 && px.r <= 251 && px.g < 160 && px.a == 255 && int(round(Color.a * 255.0)) == 250;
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
        } else if (px.r == 249) {
            float age = mod(GameTime * 24000.0 - float(c.b), 256.0);
            if (age > 200.0) age = 0.0;
            float grow = 1.0 - pow(1.0 - clamp((age + 1.0) / 7.0, 0.0, 1.0), 3.0), fade = clamp((160.0 - age) / 16.0, 0.0, 1.0);  // 160 = Smoke.LIFE
            float radius = float(c.r) / 32.0 * grow * (0.35 + 0.65 * fade);
            bhHud = vec4((corner * 2.0 - 1.0) * vec2(1.0, -1.0), age + 256.0 * float(c.g), 20.0);
            float away = length(Position);
            pos -= Position / max(away, 1e-3) * min(radius * 0.8, away * 0.8);     // 板を球の手前の面まで寄せ、中の人が板の前に出ないようにする
            pos += radius * (vec3(ModelViewMat[0][0], ModelViewMat[1][0], ModelViewMat[2][0]) * bhHud.x + vec3(ModelViewMat[0][1], ModelViewMat[1][1], ModelViewMat[2][1]) * bhHud.y);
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
    vertexColor = (beam ? vec4(1.0) : col) * (beam && px.r != 249 ? vec4(1.0) : sample_lightmap(Sampler2, UV2));
#else
    vertexColor = col;
#endif
    texCoord0 = UV0;
}
