#version 120

// Full-screen vertex pass for the Wraith world effect.

varying vec2 textureCoordinate;

void main() {
    gl_Position = ftransform();
    textureCoordinate = gl_MultiTexCoord0.xy;
}
