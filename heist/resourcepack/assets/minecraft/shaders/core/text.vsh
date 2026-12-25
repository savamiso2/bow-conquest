#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.vsh に、HUD用の合図の色を足したもの（GUIの文字だけ）。
//   rgb (254, G, B)  文字と絵: G の下2ビット = 置き場所（0 そのまま / 1 左端 / 2 右端）、上6ビット - 20 = 下へずらすpx
//                    B = 色の番号（tint）
//   rgb (253, G, B)  シェーダーで描く部品: B の上4ビット = 種類、下4ビット = 状態、G = 量や角度（0〜255）
// それ以外はバニラと同じ。番号は hud/Hud.java と合わせる。

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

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
layout(location = 4) out vec4 bhPart;    // x = 種類 + 1（0 なら普通の文字）、y = 量、z = 状態
layout(location = 5) out vec2 bhLocal;   // 部品の四角の中の位置 0〜1

const vec2 CORNERS[4] = vec2[4](vec2(0.0, 0.0), vec2(0.0, 1.0), vec2(1.0, 1.0), vec2(1.0, 0.0));

vec3 tint(int i) {
    if (i == 1) return vec3(1.000, 0.478, 0.392);   // 赤チーム
    if (i == 2) return vec3(0.490, 0.710, 1.000);   // 青チーム
    if (i == 3) return vec3(0.965, 0.753, 0.306);   // 金
    if (i == 4) return vec3(0.780, 0.737, 0.620);   // 控えめ
    if (i == 5) return vec3(0.024, 0.078, 0.094);   // 影
    if (i == 6) return vec3(1.000, 0.369, 0.286);   // 警告
    if (i == 7) return vec3(1.000, 0.957, 0.827);   // 砂の色
    return vec3(1.0);
}

void main() {
    vec3 pos = Position;
    vec4 col = Color;
    bhPart = vec4(0.0);
    bhLocal = CORNERS[gl_VertexIndex % 4];

#ifdef IS_GUI
    ivec3 c = ivec3(round(Color.rgb * 255.0));
    int side = 0;
    if (c.r == 254) {
        side = c.g % 4;
        pos.y += float(c.g / 4 - 20);
        col.rgb = tint(c.b);
    } else if (c.r == 253) {
        int kind = c.b / 16;
        side = kind == 5 ? 1 : (kind == 7 || kind == 8 || kind == 12) ? 2 : kind == 6 ? 1 + c.b % 2 : 0;
        bhPart = vec4(float(kind + 1), float(c.g) / 255.0, float(c.b % 16), 0.0);
        col.rgb = vec3(1.0);
    }
    // 左右の組は、行の中では中央から±200の所に置いてある。画面の端から12pxへ寄せる
    float halfWidth = 1.0 / ProjMat[0][0];
    if (side == 1) pos.x += 212.0 - halfWidth;
    else if (side == 2) pos.x += halfWidth - 212.0;
#endif

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = col * sample_lightmap(Sampler2, UV2);
#else
    vertexColor = col;
#endif
    texCoord0 = UV0;
}
