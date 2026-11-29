package app.finitude.ledger.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/**
 * 呼應《人生四千個禮拜》工具六：將手機畫面調為無趣的灰階工具，減少感官誘惑。
 * 使用 Canvas saveLayer + ColorMatrix 實現跨 API 版本相容的純灰階濾鏡。
 */
fun Modifier.applyGrayscaleIf(enabled: Boolean): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val matrix = ColorMatrix().apply { setToSaturation(0f) }
        val paint = Paint().apply {
            colorFilter = ColorFilter.colorMatrix(matrix)
        }
        onDrawWithContent {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(size.toRect(), paint)
                drawContent()
                canvas.restore()
            }
        }
    }
}
