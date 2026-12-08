package com.contoh.editor.media

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/** Shader GLSL Chroma Key buatan sendiri (clean-room) untuk Media3 Effect. */
@UnstableApi
class ChromaKeyGlEffect(
    private val keyColorArgb: Int,
    private val tolerance: Float,
    private val softness: Float,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaKeyShaderProgram(useHdr, keyColorArgb, tolerance, softness)
    }
}

@UnstableApi
private class ChromaKeyShaderProgram(
    useHdr: Boolean,
    keyColorArgb: Int,
    private val tolerance: Float,
    private val softness: Float,
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram
    private val r = ((keyColorArgb shr 16) and 0xFF) / 255f
    private val g = ((keyColorArgb shr 8) and 0xFF) / 255f
    private val b = (keyColorArgb and 0xFF) / 255f

    init {
        val vertexShader = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
              gl_Position = aFramePosition;
              vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """.trimIndent()

        val fragmentShader = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec3 uKeyColor;
            uniform float uTolerance;
            uniform float uSoftness;
            varying vec2 vTexSamplingCoord;
            void main() {
              vec4 color = texture2D(uTexSampler, vTexSamplingCoord);
              float dist = distance(color.rgb, uKeyColor);
              float mask = smoothstep(uTolerance, uTolerance + max(uSoftness, 0.01), dist);
              gl_FragColor = vec4(color.rgb * mask, color.a * mask);
            }
        """.trimIndent()

        program = GlProgram(vertexShader, fragmentShader)
        program.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        program.setFloatsUniform("uKeyColor", floatArrayOf(r, g, b))
        program.setFloatUniform("uTolerance", tolerance.coerceIn(0.02f, 0.8f))
        program.setFloatUniform("uSoftness", softness.coerceIn(0.01f, 0.5f))
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    override fun release() {
        super.release()
        program.delete()
    }
}
