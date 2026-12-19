#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ScopeConfig {
    float Radius;
    float Soft;
    vec3 Ring;
};

layout(location = 0) out vec4 fragColor;

float vignette(vec2 uv, float inner, float outer) {
    vec2 d = (uv - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    return smoothstep(inner, outer, length(d));
}


void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec2 d = (texCoord - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    float r = length(d);
    float outside = smoothstep(Radius, Radius + Soft, r);
    float edge = 1.0 - smoothstep(0.0, 0.006, abs(r - Radius + 0.004));
    float hair = (abs(d.x) < 0.0012 || abs(d.y) < 0.0012) && r > 0.03 && r < Radius ? 0.5 : 0.0;
    c = mix(c, Ring, max(outside, hair));
    c = mix(c, vec3(1.0, 0.85, 0.29), edge * 0.6 * (1.0 - outside));
    fragColor = vec4(c, 1.0);
}
