#version 330
#extension GL_ARB_separate_shader_objects : require

// BowConquest: vanilla 26.3 core/text.vsh + HUD markers (GUI only).
// Glyphs drawn in a marker colour are moved / drawn specially:
//   rgb (254, 1, 1)  left group  -> slide to the left edge of the screen
//   rgb (254, 1, 2)  right group -> slide to the right edge of the screen
//   rgb (254, 2, B)  feed group  -> kill / ult log, right edge of the line is drawn at +160 from the
//                    centre, slid to the top-right corner. B picks the colour: 1 red, 2 blue,
//                    3 paper, 4 keep the texture colour (icons, backdrop)
//   rgb (254, 3, B)  notice      -> short message in the actionbar line, lifted 34px above the HUD.
//                    B: 1 paper, 2 red, 3 gold, 4 aqua, 5 gray, 6 purple, 7 green
//   rgb (253, G, B)  ult ring    -> procedural ring gauge, G = fill 0..255, B = role index
// Everything else renders exactly like vanilla.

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
layout(location = 4) out vec4 bcMarker;   // x = kind (0 none, 1 ring), y = fill, z = role
layout(location = 5) out vec2 bcLocal;    // 0..1 inside the glyph quad

const vec2 CORNERS[4] = vec2[4](vec2(0.0, 0.0), vec2(0.0, 1.0), vec2(1.0, 1.0), vec2(1.0, 0.0));

void main() {
    vec3 pos = Position;
    bcMarker = vec4(0.0);
    bcLocal = CORNERS[gl_VertexIndex % 4];
    vec4 col = Color;

#ifdef IS_GUI
    ivec3 c = ivec3(round(Color.rgb * 255.0));
    float guiW = 2.0 / ProjMat[0][0];
    float hw = guiW * 0.5;
    if (c.r == 254 && c.g == 1 && (c.b == 1 || c.b == 2)) {
        if (c.b == 1) pos.x += min(0.0, 222.0 - hw);   // left group: leftmost glyph lands 14px from the edge
        else          pos.x += max(0.0, hw - 214.0);   // right group: rightmost glyph lands 14px from the edge
        col = vec4(1.0, 1.0, 1.0, Color.a);
    } else if (c.r == 254 && c.g == 2 && c.b >= 1 && c.b <= 4) {
        pos.x += max(0.0, hw - 166.0);
        if (c.b == 1)      col = vec4(0.886, 0.349, 0.369, Color.a);
        else if (c.b == 2) col = vec4(0.310, 0.608, 0.910, Color.a);
        else if (c.b == 3) col = vec4(1.0, 0.910, 0.784, Color.a);
        else               col = vec4(1.0, 1.0, 1.0, Color.a);
    } else if (c.r == 254 && c.g == 3 && c.b >= 1 && c.b <= 7) {
        pos.y -= 34.0;
        vec3 nc = vec3(1.0, 0.910, 0.784);
        if (c.b == 2)      nc = vec3(0.886, 0.349, 0.369);
        else if (c.b == 3) nc = vec3(1.0, 0.847, 0.290);
        else if (c.b == 4) nc = vec3(0.435, 0.827, 1.0);
        else if (c.b == 5) nc = vec3(0.70, 0.66, 0.70);
        else if (c.b == 6) nc = vec3(0.753, 0.549, 1.0);
        else if (c.b == 7) nc = vec3(0.498, 0.831, 0.541);
        col = vec4(nc, Color.a);
    } else if (c.r == 253) {
        bcMarker = vec4(1.0, float(c.g) / 255.0, float(c.b), 0.0);
        col = vec4(1.0, 1.0, 1.0, Color.a);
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
