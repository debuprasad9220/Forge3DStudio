package com.forge3d.cad.engine

import android.opengl.GLES32
import android.util.Log

object CadShaders {

    private const val TAG = "CadShaders"

    /** Lit PBR-inspired Blinn-Phong shader for solid and X-ray CAD meshes. */
    const val MESH_VERTEX_SHADER = """#version 320 es
        precision highp float;
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec3 aNormal;

        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform mat3 uNormalMatrix;

        out vec3 vWorldPos;
        out vec3 vNormal;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(uNormalMatrix * aNormal);
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val MESH_FRAGMENT_SHADER = """#version 320 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;

        uniform vec3 uBaseColor;
        uniform vec3 uCameraPos;
        uniform float uAlpha;
        uniform float uSelected;
        uniform float uIsWire;

        out vec4 fragColor;

        void main() {
            if (uIsWire > 0.5) {
                vec3 wireCol = mix(vec3(0.65, 0.70, 0.78), vec3(0.90, 0.04, 0.08), uSelected);
                fragColor = vec4(wireCol, 0.92);
                return;
            }

            vec3 n = normalize(gl_FrontFacing ? vNormal : -vNormal);
            vec3 viewDir = normalize(uCameraPos - vWorldPos);

            // Studio 3-point CAD lighting (Z-up)
            vec3 keyDir = normalize(vec3(0.55, -0.65, 0.85));
            vec3 fillDir = normalize(vec3(-0.70, 0.45, 0.35));
            vec3 rimDir = normalize(vec3(-0.20, 0.80, -0.25));

            float diffKey = max(dot(n, keyDir), 0.0);
            float diffFill = max(dot(n, fillDir), 0.0) * 0.38;
            float diffRim = max(dot(n, rimDir), 0.0) * 0.25;

            vec3 halfVec = normalize(keyDir + viewDir);
            float spec = pow(max(dot(n, halfVec), 0.0), 40.0) * 0.35;

            // Subtle Fresnel rim highlight for selection & X-ray depth
            float fresnel = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0);

            vec3 ambient = uBaseColor * 0.22;
            vec3 lit = ambient + uBaseColor * (diffKey * 0.82 + diffFill + diffRim) + vec3(spec);

            // Selection red rim glow (#E50914)
            vec3 selectTint = vec3(0.90, 0.04, 0.08) * fresnel * 0.95 * uSelected;
            lit += selectTint;

            // X-ray edge boost
            float alpha = uAlpha < 0.99 ? clamp(uAlpha + fresnel * 0.45, 0.15, 0.95) : 1.0;

            fragColor = vec4(lit, alpha);
        }
    """

    /** Simple per-vertex color shader for grid lines, axes, bounding boxes, and gizmos. */
    const val LINE_VERTEX_SHADER = """#version 320 es
        precision highp float;
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec4 aColor;

        uniform mat4 uVpMatrix;
        out vec4 vColor;

        void main() {
            vColor = aColor;
            gl_Position = uVpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val LINE_FRAGMENT_SHADER = """#version 320 es
        precision highp float;
        in vec4 vColor;
        out vec4 fragColor;

        void main() {
            fragColor = vColor;
        }
    """

    fun compileProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES32.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES32.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES32.glCreateProgram()
        GLES32.glAttachShader(program, vs)
        GLES32.glAttachShader(program, fs)
        GLES32.glLinkProgram(program)

        val status = IntArray(1)
        GLES32.glGetProgramiv(program, GLES32.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES32.glGetProgramInfoLog(program)}")
            GLES32.glDeleteProgram(program)
            return 0
        }
        GLES32.glDeleteShader(vs)
        GLES32.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES32.glCreateShader(type)
        GLES32.glShaderSource(shader, src)
        GLES32.glCompileShader(shader)
        val status = IntArray(1)
        GLES32.glGetShaderiv(shader, GLES32.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES32.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
