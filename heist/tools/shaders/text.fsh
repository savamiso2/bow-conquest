#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.fsh に、HUDの光とゲージの縞を足したもの。text.vsh を参照。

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
layout(location = 4) in vec4 bhHud;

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


// HUDの絵。テクスチャの不透明度が目印（254 = 縁の光が走る、252 = ゲージの縞が流れる）
vec4 hudArt(vec4 tex) {
    int mark = int(floor(tex.a * 255.0 + 0.5));
    if (bhHud.w < 0.5 || mark < 252) return tex;
    vec3 c = tex.rgb;
    if (mark == 254 && bhHud.z > 0.0) {
        float d = abs(bhHud.x + (0.5 - bhHud.y) * 0.08 - (bhHud.z * 1.3 - 0.15));
        c += vec3(0.62, 0.55, 0.36) * smoothstep(0.10, 0.0, d);
    } else if (mark == 252) {
        vec2 px = floor(bhHud.xy * vec2(32.0, 7.0));     // 絵は幅32で、大きい順に並ぶので縞がつながる
        c *= mod(px.x + px.y - floor(bhHud.z * 8.0), 8.0) < 3.0 ? 1.12 : 0.88;
    }
    return vec4(c, 1.0);
}

void main() {
    #ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
    #else
    vec4 texColor = hudArt(texture(Sampler0, texCoord0));
    #endif

    vec4 color = texColor * vertexColor * ColorModulator;

    if (color.a < 0.1) {
        discard;
    }

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
