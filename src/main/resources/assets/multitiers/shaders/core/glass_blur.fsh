#version 330

// Separable gaussian blur (9 taps folded into 5 bilinear taps).
// Params.xy = direction, Params.z = step in source texels.
uniform sampler2D InSampler;

layout(std140) uniform GlassBlur {
    vec4 Params;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 texel = 1.0 / vec2(textureSize(InSampler, 0));
    vec2 stepv = Params.xy * texel * Params.z;

    vec3 c = texture(InSampler, texCoord).rgb * 0.2270270270;
    c += texture(InSampler, texCoord + stepv * 1.3846153846).rgb * 0.3162162162;
    c += texture(InSampler, texCoord - stepv * 1.3846153846).rgb * 0.3162162162;
    c += texture(InSampler, texCoord + stepv * 3.2307692308).rgb * 0.0702702703;
    c += texture(InSampler, texCoord - stepv * 3.2307692308).rgb * 0.0702702703;

    fragColor = vec4(c, 1.0);
}
