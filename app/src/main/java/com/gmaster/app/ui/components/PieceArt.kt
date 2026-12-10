package com.gmaster.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.gmaster.app.R
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side

/**
 * Bundled Staunton piece artwork, rendered once at 384 px from vector originals.
 *
 * A real illustrated set replaces the old Unicode glyphs, whose shape depended on
 * whichever font the device happened to provide. That font dependence was what made
 * outlines look uneven or clipped on physical devices.
 */
object PieceArt {
    fun resource(type: Int, side: Side): Int? = when (side) {
        Side.WHITE -> when (type) {
            Pieces.PAWN -> R.drawable.piece_wp
            Pieces.KNIGHT -> R.drawable.piece_wn
            Pieces.BISHOP -> R.drawable.piece_wb
            Pieces.ROOK -> R.drawable.piece_wr
            Pieces.QUEEN -> R.drawable.piece_wq
            Pieces.KING -> R.drawable.piece_wk
            else -> null
        }
        Side.BLACK -> when (type) {
            Pieces.PAWN -> R.drawable.piece_bp
            Pieces.KNIGHT -> R.drawable.piece_bn
            Pieces.BISHOP -> R.drawable.piece_bb
            Pieces.ROOK -> R.drawable.piece_br
            Pieces.QUEEN -> R.drawable.piece_bq
            Pieces.KING -> R.drawable.piece_bk
            else -> null
        }
    }
}

/** Decoded piece images for the board canvas. Loaded once per board. */
class PieceSprites(private val images: Map<Int, ImageBitmap>) {

    fun get(type: Int, side: Side): ImageBitmap? = images[key(type, side)]

    private fun key(type: Int, side: Side): Int =
        type * 2 + if (side == Side.WHITE) 0 else 1
}

@Composable
fun rememberPieceSprites(): PieceSprites {
    val context = LocalContext.current
    return remember(context) {
        val images = buildMap {
            for (side in listOf(Side.WHITE, Side.BLACK)) {
                for (type in Pieces.PAWN..Pieces.KING) {
                    val id = PieceArt.resource(type, side) ?: continue
                    decode(context, id)?.let { put(type * 2 + if (side == Side.WHITE) 0 else 1, it) }
                }
            }
        }
        PieceSprites(images)
    }
}

private fun decode(context: Context, id: Int): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inScaled = false }
    return BitmapFactory.decodeResource(context.resources, id, options)?.asImageBitmap()
}

/**
 * The same artwork as a composable, used by the promotion chooser and captured-piece
 * strips. [fontSize] is kept as the size argument for the call sites that predate it.
 */
@Composable
fun PieceGlyph(
    type: Int,
    side: Side,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val id = PieceArt.resource(type, side) ?: return
    Image(
        painter = painterResource(id),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(fontSize.value.dp),
    )
}
