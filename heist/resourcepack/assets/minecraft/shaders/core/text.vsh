#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.vsh に、HUD用の合図の色を足したもの（GUIの文字だけ）。
//   rgb (254, G, B)  文字: G / 4 - 40 = 下へずらすpx、B = 色の番号（tint）
//   rgb (253, G, B)  絵: G = 光が走る位置（0〜255、0 は光らない）、B = 色の番号
// 時間はサーバーから G で受け取る。それ以外はバニラと同じ。番号は hud/Hud.java と合わせる。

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
layout(location = 4) out vec4 bhHud;     // xy = 絵の中の位置 0〜1、z = 光の位置、w = 1 ならHUDの絵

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

void main() {
    vec3 pos = Position;
    vec4 col = Color;
    bhHud = vec4(CORNERS[gl_VertexIndex % 4], 0.0, 0.0);

#ifdef IS_GUI
    ivec3 c = ivec3(round(Color.rgb * 255.0));
    if (c.r == 254) {
        pos.y += float(c.g / 4 - 40);
        col.rgb = tint(c.b);
    } else if (c.r == 253) {
        bhHud.zw = vec2(float(c.g) / 255.0, 1.0);
        col.rgb = tint(c.b);
    }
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
