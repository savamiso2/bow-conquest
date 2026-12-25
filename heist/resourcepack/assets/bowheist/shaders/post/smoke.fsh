#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform SmokeConfig {
    float Amount;
    vec3 Color;
};

layout(location = 0) out vec4 fragColor;

float vignette(vec2 uv, float inner, float outer) {
    vec2 d = (uv - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    return smoothstep(inner, outer, length(d));
}

#include <minecraft:globals.glsl>

float grain(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 h = fract(sin(vec4(0.0, 1.0, 57.0, 58.0) + dot(i, vec2(1.0, 57.0))) * 43758.547);
    return mix(mix(h.x, h.y, f.x), mix(h.z, h.w, f.x), f.y);
}

float billow(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * grain(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + 17.0;
        a *= 0.5;
    }
    return v;
}

void main() {
    float t = GameTime * 1200.0, aspect = OutSize.x / OutSize.y;
    vec2 p = (texCoord - 0.5) * vec2(aspect, 1.0) * 2.6;
    vec2 swirl = vec2(billow(p + vec2(0.0, -t * 0.35)), billow(p + vec2(5.2, t * 0.28)));
    float puff = billow(p * 1.1 + 2.6 * swirl + vec2(t * 0.22, -t * 0.30));

    // 奥の景色は、煙のゆれに合わせて歪み、輪郭が分からないくらいぼける
    vec2 at = texCoord + (swirl - 0.5) * 0.07 * Amount;
    vec3 c = vec3(0.0);
    for (int i = 0; i < 20; i++) {
        float r = sqrt((float(i) + 0.5) / 20.0) * 0.045 * Amount, g = float(i) * 2.39996;
        c += texture(InSampler, clamp(at + vec2(cos(g) / aspect, sin(g)) * r, 0.001, 0.999)).rgb;
    }
    c /= 20.0;

    float gap = smoothstep(0.42, 0.30, puff) * (1.0 - 0.7 * vignette(texCoord, 0.2, 0.8));
    float cover = clamp(Amount * (0.975 - 0.30 * gap), 0.0, 1.0);
    vec3 smoke = Color * mix(0.50, 1.22, smoothstep(0.25, 0.72, puff));
    fragColor = vec4(mix(c, smoke, cover), 1.0);
}
