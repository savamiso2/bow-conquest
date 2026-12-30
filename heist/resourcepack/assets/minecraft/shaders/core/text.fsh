#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.fsh に、HUDの光とゲージの縞を足したもの。text.vsh を参照。

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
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
    if (bhHud.w < 0.5 || bhHud.w > 1.5 || mark < 252) return tex;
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

#ifdef IS_GUI
// 見出し（ロゴなど）。止まった瞬間に白く光り、光の筋が走り、最後は左から金の粉になって消える。text.vsh の titleMove と合わせる
vec4 titleArt(vec4 tex) {
    int kind = int(floor(bhHud.w + 0.5)) - 10;
    float x = bhHud.x, y = bhHud.y, age = bhHud.z;
    float life = kind == 0 ? 50.0 : kind == 1 ? 58.0 : kind == 4 ? 44.0 : 19.0, shine = kind == 0 ? 13.0 : kind == 1 ? 24.0 : kind == 4 ? 12.0 : 7.0;
    vec3 c = tex.rgb;
    float hit = age < 4.5 ? 0.0 : max(0.0, 1.0 - (age - 4.5) / 5.0);
    c = mix(c, vec3(1.0, 0.98, 0.90), hit * 0.7);
    float run = (age - shine) / 14.0;
    if (run > 0.0 && run < 1.0) c += vec3(0.45, 0.42, 0.32) * smoothstep(0.07, 0.0, abs(x + (0.5 - y) * 0.16 - (run * 1.3 - 0.15)));
    float gone = clamp((age - life + 10.0) / 10.0, 0.0, 1.0) * 1.25;
    if (kind == 2 || kind == 3) gone = clamp((age - 14.0) / 5.0, 0.0, 1.0) * 1.25;
    if (gone > 0.0) {
        vec2 dot_ = floor(texCoord0 * vec2(textureSize(Sampler0, 0)));
        float left = x * 0.6 + fract(sin(dot(dot_, vec2(12.9898, 78.233))) * 43758.547) * 0.4 - gone + 0.1;
        if (left < 0.0) tex.a = 0.0;
        c = mix(c, vec3(1.0, 0.86, 0.45), smoothstep(0.16, 0.0, left));
    }
    return vec4(c, tex.a * clamp(age / 2.0, 0.0, 1.0));
}
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 5) in vec3 bhA;
layout(location = 6) in vec3 bhB;
layout(location = 7) in vec3 bhPos;
layout(location = 8) in vec4 bhPart;
layout(location = 9) in vec3 bhJoint;

const float BEAM_PARTS = 10.0;

// 視線 ray が曲線 from + t * step - t(1 - t) / 2 * turn にどれだけ近いか
float gap(vec3 from, vec3 step_, vec3 turn, vec3 ray, float t) {
    return length(cross(from + t * step_ - 0.5 * t * (1.0 - t) * turn, ray));
}

// 視線に一番近い線の上の点。x = 手元からの割合、y = 線からの距離（符号は曲線のどちら側か）。
// 線全体は1本の放物線なので、この区切りの両端と向きから隣の区切りの分まで分かる。どの区切りから見ても同じ値になり、継ぎ目が出ない
vec2 nearest(float part) {
    // 端ぴったりの画素では反対側の点が割り出せないので、その端の向きへまっすぐ伸ばす
    float w = bhPart.w;
    vec3 from = w > 0.999 ? bhJoint - 0.3 * bhB : (bhJoint - bhPart.xyz) / (1.0 - w);
    vec3 to = w < 0.001 ? bhJoint + 0.3 * bhA : bhPart.xyz / w;
    vec3 chord = to - from, ray = normalize(bhPos);
    float len = length(chord), c = dot(bhA, bhB), e = 1.01;
    vec2 r = vec2(dot(bhA, chord), dot(bhB, chord)) * 2.0 + 0.01 * len;
    vec2 speed = vec2(e * r.x - c * r.y, e * r.y - c * r.x) / (e * e - c * c);
    vec3 turn = bhB * speed.y - bhA * speed.x;

    float lo = max(-part, -1.0), hi = min(BEAM_PARTS - part, 2.0), best = 0.0, near = 1e9;
    for (int i = 0; i <= 10; i++) {
        float t = mix(lo, hi, float(i) / 10.0), g = gap(from, chord, turn, ray, t);
        if (g < near) {
            near = g;
            best = t;
        }
    }
    float h = (hi - lo) / 20.0;
    for (int i = 0; i < 7; i++) {
        float l = max(lo, best - h), m = min(hi, best + h), gl = gap(from, chord, turn, ray, l), gm = gap(from, chord, turn, ray, m);
        if (gl < near) { near = gl; best = l; }
        if (gm < near) { near = gm; best = m; }
        h *= 0.5;
    }
    if (abs(best - 0.5) > 1.4) near = 9.0;      // もっと離れた区切りが受け持つ所
    vec3 at = from + best * chord - 0.5 * best * (1.0 - best) * turn, way = chord + (best - 0.5) * turn;
    return vec2((part + best) / BEAM_PARTS, near * (dot(cross(at, way), ray * dot(at, ray) - at) < 0.0 ? -1.0 : 1.0));
}

float wobble(float x) {
    float i = floor(x), f = fract(x);
    vec2 h = fract(sin(vec2(i, i + 1.0) * 12.9898) * 43758.547);
    return mix(h.x, h.y, f * f * (3.0 - 2.0 * f)) * 2.0 - 1.0;
}

// 掴む線。白い芯と、チームの色のにじみ。手元から戦利品へ光の粒が流れ、綱引き中は稲妻のように割れて震える
vec4 grabBeam(vec4 b) {
    int kind = int(floor(b.w + 0.5)) - 2;
    bool tug = kind >= 2;
    float t = GameTime * 1200.0, s, y;
    vec2 at = nearest(floor(b.x + 0.5));
    s = at.x;
    y = at.y / ((tug ? 0.24 : 0.12 + 0.07 * b.z) * mix(0.35, 1.0, smoothstep(0.0, 0.35, s)));
    vec3 team = (kind & 1) == 1 ? vec3(0.16, 0.47, 1.00) : vec3(1.00, 0.20, 0.13);
    vec3 pale = (kind & 1) == 1 ? vec3(0.72, 0.88, 1.00) : vec3(1.00, 0.80, 0.68);

    float run = fract(s * 2.5 - t * (1.1 + 0.9 * b.z));
    float pulse = smoothstep(0.55, 0.92, run) * smoothstep(1.0, 0.94, run);
    float hot = tug ? 1.0 : pulse;

    float hold = min(1.0, 5.0 * min(s, 1.0 - s));     // 両端は手元と掴んだ点に留める
    float d = abs(y - (tug ? 0.0 : 0.10 * hold * sin(s * 9.0 - t * 5.0)));
    float core = smoothstep(0.17 + 0.09 * pulse, 0.05 + 0.05 * pulse, d);
    float rim = max(0.0, 1.0 - abs(y)), halo = rim * rim * rim;
    if (tug) {
        float k = floor(t * 24.0);
        float a = abs(y - 0.55 * hold * wobble(s * 13.0 + k * 7.3)), c = abs(y - 0.70 * hold * wobble(s * 9.0 - k * 5.1 + 40.0));
        core = max(smoothstep(0.13, 0.03, a), 0.75 * smoothstep(0.09, 0.02, c));
        halo = max(halo * 0.8, 0.8 * pow(max(0.0, 1.0 - 1.6 * min(a, c)), 3.0) * min(1.0, rim * 3.0));
    }
    vec3 rgb = mix(team, pale, clamp(halo * 0.35 + hot * 0.25, 0.0, 1.0));
    rgb = mix(rgb, vec3(1.0), core * (0.72 + 0.28 * hot));
    float alpha = max(core, halo * (0.55 + 0.15 * b.z + 0.25 * hot));
    return vec4(rgb, alpha * smoothstep(0.0, 0.04, s));
}

// 狙っている物を囲む枠。出るときは外から寄って止まり、掴むと内へ閉じて消える
vec4 grabMark(vec4 b) {
    int kind = int(floor(b.w + 0.5)) - 6;
    bool taken = kind >= 4;
    kind &= 3;
    vec3 tone = kind == 1 ? vec3(1.00, 0.55, 0.20) : kind == 2 ? vec3(0.95, 0.27, 0.24) : kind == 3 ? vec3(0.50, 0.93, 0.62) : vec3(1.00, 0.84, 0.40);
    float t = GameTime * 1200.0, px = max(bhA.z, 0.6) * 0.0042;      // 線の太さは距離によらず同じに見せる
    float in_ = 1.0 - pow(1.0 - min(1.0, b.z / 5.0), 3.0), out_ = min(1.0, b.z / 5.0);
    float grow = taken ? 1.0 - 0.45 * out_ * out_ : 1.0 + 0.45 * (1.0 - in_) + 0.02 * sin(t * 4.0);
    vec2 size = bhA.xy * grow, p = abs(b.xy), q = p - size;
    float arm = clamp(min(size.x, size.y) * 0.45, 0.07, 0.24);
    float d = min(length(vec2(q.x, q.y - clamp(q.y, -arm, 0.0))), length(vec2(q.x - clamp(q.x, -arm, 0.0), q.y)));
    float line = smoothstep(px * 1.6, px * 0.7, d), edge = smoothstep(px * 3.0, px * 2.0, d), glow = exp(-d / (px * 5.0));
    float shine = pow(max(0.0, sin(atan(b.y, b.x) - t * 2.6)), 24.0);
    vec3 rgb = mix(tone, vec3(1.0), taken ? 0.8 : 0.25 + 0.6 * shine);
    rgb = mix(mix(tone, rgb * 0.12, edge * (1.0 - line)), rgb, line);
    float show = taken ? 1.0 - out_ : in_;
    return vec4(rgb, max(max(line, edge * 0.65), glow * (0.40 + 0.35 * shine)) * show);
}

float puffNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 h = fract(sin(vec4(0.0, 1.0, 57.0, 58.0) + dot(i, vec2(1.0, 57.0))) * 43758.547);
    return mix(mix(h.x, h.y, f.x), mix(h.z, h.w, f.x), f.y);
}

// 煙のかたまり1つ。中は完全に不透明で、向こうの人が透けない。ドットの粗さと4段の濃淡で、ゲームの絵にそろえる
vec4 smokePuff(vec4 b) {
    float seed = floor(b.z / 256.0), age = b.z - 256.0 * seed, t = age * 0.05;
    vec2 p = (floor(b.xy * 16.0) + 0.5) / 16.0, q = p * 2.2 + seed * 7.31;
    float n = 0.6 * puffNoise(q + vec2(0.0, -t * 0.5)) + 0.4 * puffNoise(q * 2.3 + vec2(t * 0.6, -t * 0.9));
    float d = length(p) + (n - 0.5) * 0.42;
    if (d > 0.80) return vec4(0.0);
    float light = 0.50 + 0.30 * p.y + 0.75 * (n - 0.5) - 0.25 * smoothstep(0.45, 0.80, d);
    float step_ = clamp(floor(light * 4.0 + 0.5) / 4.0, 0.0, 1.0);
    return vec4(mix(vec3(0.33, 0.32, 0.36), vec3(0.80, 0.79, 0.82), step_), 1.0);
}
#endif

void main() {
    #ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
    #else
    vec4 texColor = hudArt(texture(Sampler0, texCoord0));
    #endif

    #if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    if (bhHud.w > 1.5) texColor = bhHud.w > 19.5 ? smokePuff(bhHud) : bhHud.w > 5.5 ? grabMark(bhHud) : grabBeam(bhHud);
    #endif

    #if defined(IS_GUI) && !defined(IS_GRAYSCALE)
    if (bhHud.w > 9.5) texColor = titleArt(texture(Sampler0, texCoord0));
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
