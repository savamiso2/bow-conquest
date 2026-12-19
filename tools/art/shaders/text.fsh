#version 330
#extension GL_ARB_separate_shader_objects : require

// BowConquest: vanilla 26.3 core/text.fsh + procedural ult ring (see text.vsh).

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#endif

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec4 bcMarker;
layout(location = 5) in vec2 bcLocal;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif

    #if !defined(IS_SEE_THROUGH) && !defined(IS_GUI)

    #ifdef OIT_ACCUMULATE
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = FogColor;
    #endif

    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
    #endif

    return color;
}

vec3 roleColor(float r) {
    if (r < 0.5) return vec3(0.886, 0.349, 0.369);   // assault
    if (r < 1.5) return vec3(0.663, 0.478, 0.878);   // sniper
    if (r < 2.5) return vec3(1.000, 0.847, 0.290);   // recon
    if (r < 3.5) return vec3(0.435, 0.702, 0.784);   // defense
    return vec3(0.498, 0.831, 0.541);                // support
}

// Pixel-crisp ring gauge on a 48x48 grid, filling clockwise from the top.
vec4 ring(vec2 uv, float fill, float role) {
    const float N = 48.0;
    vec2 p = (floor(uv * N) + 0.5) / N - 0.5;          // -0.5..0.5, snapped to dots
    float r = length(p) * N;                             // radius in dots
    if (r > 23.6 || r < 18.4) return vec4(0.0);
    float a = atan(p.x, -p.y);                           // 0 at top, clockwise
    float t = (a < 0.0 ? a + 6.2831853 : a) / 6.2831853;
    bool edge = r > 22.6 || r < 19.4;
    vec3 ink = vec3(0.071, 0.039, 0.090);
    if (edge) return vec4(ink, 0.85);
    if (fill >= 0.999) return vec4(1.0, 0.910, 0.784, 1.0);   // full: paper colour
    if (t <= fill) return vec4(roleColor(role), 1.0);
    return vec4(ink, 0.55);
}

void main() {
    #ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
    #else
    vec4 texColor = texture(Sampler0, texCoord0);
    #endif

    vec4 color = texColor * vertexColor * ColorModulator;

    if (bcMarker.x > 0.5) {
        color = ring(bcLocal, bcMarker.y, bcMarker.z);
        color.a *= vertexColor.a * ColorModulator.a;
    }

    if (color.a < 0.1) {
        discard;
    }

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
