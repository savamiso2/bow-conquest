#version 330
#extension GL_ARB_separate_shader_objects : require

// 26.3 の4頂点クアッドでも 26.4 の3頂点でも動く全画面頂点シェーダー
layout(location = 0) out vec2 texCoord;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord = uv;
}
