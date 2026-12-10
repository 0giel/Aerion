#version 330
#extension GL_ARB_separate_shader_objects : require

// Motion blur (Aerion): this frame mixed with the last mixed one.
uniform sampler2D InSampler;
uniform sampler2D PreviousSampler;

layout(std140) uniform MotionConfig {
    float Strength;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 before = texture(PreviousSampler, texCoord).rgb;
    fragColor = vec4(mix(now, before, Strength), 1.0);
}
