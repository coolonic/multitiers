#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    vec3 CameraOffset;
    vec2 ScreenSize;
    float GlintAlpha;
    float GameTime;
    int MenuBlurRadius;
    int UseRgss;
};

// Sampler0 = pre-blurred copy of the game frame (screen aligned).
uniform sampler2D Sampler0;

in vec2 texCoord0;   // 0..1 across the panel quad
in vec4 vertexColor; // r = corner radius px, g = refraction px, b = light theme, a = opacity

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    // Panel size in framebuffer pixels, recovered from the UV derivatives.
    vec2 sz = 1.0 / max(vec2(abs(dFdx(texCoord0.x)), abs(dFdy(texCoord0.y))), vec2(1e-6));
    float radius = min(vertexColor.r * 255.0, min(sz.x, sz.y) * 0.5);
    float refr = vertexColor.g * 255.0;
    float light = vertexColor.b;
    float opacity = vertexColor.a;

    // Signed distance to the rounded rectangle (negative inside).
    vec2 p = (texCoord0 - 0.5) * sz;
    vec2 q = abs(p) - (sz * 0.5 - radius);
    vec2 m = max(q, 0.0);
    float d = length(m) + min(max(q.x, q.y), 0.0) - radius;
    float mask = clamp(0.5 - d, 0.0, 1.0);
    if (mask <= 0.0) {
        discard;
    }
    float e = -d; // distance in from the edge, px

    // Outward normal of the shape (screen space, y up).
    vec2 g;
    if (dot(m, m) > 0.0) {
        g = normalize(m) * sign(p);
    } else if (q.x > q.y) {
        g = vec2(sign(p.x), 0.0);
    } else {
        g = vec2(0.0, sign(p.y));
    }
    g.y = -g.y;

    // Lens refraction: content bends near the rim, with a little chromatic split.
    float bevel = max(12.0, radius * 1.4);
    float t = clamp(1.0 - e / bevel, 0.0, 1.0);
    vec2 bend = g * refr * t * t;
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    vec2 px = 1.0 / ScreenSize;
    vec3 col;
    col.r = texture(Sampler0, uv + bend * px * 0.85).r;
    col.g = texture(Sampler0, uv + bend * px).g;
    col.b = texture(Sampler0, uv + bend * px * 1.2).b;

    // Frosted glass tone: boost saturation, then tint toward the theme colour.
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(lum), col, 1.35);
    vec3 tintDark = vec3(0.055, 0.065, 0.10);
    vec3 tintLight = vec3(0.94, 0.96, 1.0);
    col = mix(col, mix(tintDark, tintLight, light), mix(0.40, 0.52, light));

    // Soft sheen from the top-left plus a faint vertical falloff.
    float sheen = clamp(1.0 - (texCoord0.x * 0.6 + texCoord0.y * 0.9), 0.0, 1.0);
    col += sheen * mix(0.07, 0.05, light);

    // Directional specular on the bevel and a thin bright rim.
    vec2 lightDir = normalize(vec2(-0.55, 0.85));
    float facing = max(dot(g, lightDir), 0.0);
    col += t * t * facing * 0.20;
    float rim = smoothstep(1.8, 0.0, e);
    col += rim * (0.22 + 0.55 * pow(facing, 1.4));
    col -= rim * (1.0 - facing) * 0.04 * light;

    // Fine grain keeps the blur from banding.
    col += (hash(gl_FragCoord.xy) - 0.5) * 0.022;

    fragColor = vec4(clamp(col, 0.0, 1.0), mask * opacity);
}
