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


void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = 0.6 + 0.4 * vignette(texCoord, 0.0, 0.7);
    c = mix(c, Color, Amount * v);
    fragColor = vec4(c, 1.0);
}
