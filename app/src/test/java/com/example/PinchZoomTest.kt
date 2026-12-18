package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.example.ui.components.FocalZoomMath
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.findLazyListFocalAnchor
import com.example.ui.components.rememberFocalPinchZoomState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PinchZoomTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `focal transform keeps pinched centroid fixed across zoom and pan`() {
        val basePoint = Offset(720f, 940f)
        val startCentroid = basePoint
        var ratio = 1f
        var offset = Offset.Zero

        // Acercar 1.8x centrado en (720, 940) sin desplazamiento
        val step1 = FocalZoomMath.stepFocalTransform(
            currentRatio = ratio,
            currentOffset = offset,
            previousCentroid = startCentroid,
            currentCentroid = startCentroid,
            zoomChange = 1.8f,
            minRatio = 0.5f,
            maxRatio = 3.0f
        )
        ratio = step1.first
        offset = step1.second

        val mapped1 = offset + basePoint * ratio
        assertEquals(startCentroid.x, mapped1.x, 1e-3f)
        assertEquals(startCentroid.y, mapped1.y, 1e-3f)

        // Paneo de (+45, -30) mientras sigue ampliando 1.25x
        val nextCentroid = startCentroid + Offset(45f, -30f)
        val step2 = FocalZoomMath.stepFocalTransform(
            currentRatio = ratio,
            currentOffset = offset,
            previousCentroid = startCentroid,
            currentCentroid = nextCentroid,
            zoomChange = 1.25f,
            minRatio = 0.5f,
            maxRatio = 3.0f
        )
        ratio = step2.first
        offset = step2.second

        val mapped2 = offset + basePoint * ratio
        assertEquals(nextCentroid.x, mapped2.x, 1e-3f)
        assertEquals(nextCentroid.y, mapped2.y, 1e-3f)
    }

    @Test
    fun `centered and linear scroll target math preserve exact viewport pixel`() {
        // Caso centrado (p. ej. Writer/PDF/Impress al 100% -> 200% sobre borde derecho)
        val viewportW = 1000f
        val pageOld = 952f
        val pad = 24f
        val targetX = 800f
        val pageNew = pageOld * 2f

        val scrollX = FocalZoomMath.computeCenteredContentTargetScroll(
            viewportSizePx = viewportW,
            scaledContentSizeOld = pageOld,
            symmetricPaddingPx = pad,
            scrollOldPx = 0f,
            scaledContentSizeNew = pageNew,
            viewportPosOld = targetX,
            viewportPosNew = targetX
        )

        // En el nuevo layout: rowW = 1904 + 48 = 1952; borde izq página en fila = 24;
        // docFraction = (800 - 24) / 952; en nueva página ese punto está a 24 + docFraction * 1904
        val docFrac = (800f - 24f) / pageOld
        val renderedX = (24f + docFrac * pageNew) - scrollX.toFloat()
        assertEquals(targetX, renderedX, 1.5f)

        // Caso lineal (Calc con cabecera fija de 42 -> 84 y scroll previo)
        val scrollCalc = FocalZoomMath.computeLinearTargetScroll(
            oldScrollPx = 150f,
            oldZoomScale = 1f,
            newZoomScale = 2f,
            oldViewportPos = 500f,
            newViewportPos = 500f,
            stickyHeaderOldPx = 42f,
            stickyHeaderNewPx = 84f
        )
        // docPos = 500 - 42 + 150 = 608 -> a 2x es 1216 -> pantalla = 84 + 1216 - scrollCalc == 500 -> scrollCalc = 800
        assertEquals(800, scrollCalc)
    }

    @Test
    fun `lazyColumn layoutInfo item offset aligns cleanly with contentPadding`() {
        lateinit var listState: LazyListState
        var item0YInList = -1f
        val itemHeightState = mutableStateOf(180.dp)

        composeRule.setContent {
            listState = rememberLazyListState()
            val currentHeight = itemHeightState.value
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
            ) {
                items(10) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(currentHeight)
                            .then(
                                if (idx == 0) {
                                    Modifier.onGloballyPositioned { coords ->
                                        item0YInList = coords.positionInParent().y
                                    }
                                } else Modifier
                            )
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val info0 = listState.layoutInfo
        val firstVis = info0.visibleItemsInfo.first()
        val computedItem0Y = firstVis.offset.toFloat() + info0.beforeContentPadding.toFloat()
        assertEquals(item0YInList, computedItem0Y, 1.5f)

        // Probar scroll al ancla focal en item 3 con fracción 0.5 al duplicar la altura real del ítem
        val (targetIdx, targetOff) = FocalZoomMath.computeLazyListTargetPosition(
            layoutInfo = info0,
            anchorItemIndex = 3,
            anchorFractionInItem = 0.5f,
            targetViewportPosPx = 150f,
            estimatedItemSizeAfterZoom = { firstVis.size * 2 }
        )
        itemHeightState.value = 360.dp
        composeRule.waitForIdle()
        runBlocking {
            listState.scrollToItem(targetIdx, targetOff)
        }
        composeRule.waitForIdle()

        val infoAfter = listState.layoutInfo
        val vis3 = infoAfter.visibleItemsInfo.firstOrNull { it.index == 3 }
        assertTrue(vis3 != null)
        val anchorCenterY = vis3!!.offset.toFloat() + infoAfter.beforeContentPadding.toFloat() + vis3.size * 0.5f
        assertEquals(150f, anchorCenterY, 3f)
    }

    @Test
    fun `two finger pinch updates focal zoom while single finger scroll passes through`() {
        var pinchStarted = false
        var pinchEnded = false
        var latestScale = 1f
        var latestOffset = Offset.Zero
        lateinit var listState: LazyListState

        composeRule.setContent {
            val pinchState = rememberFocalPinchZoomState(100f)
            listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .size(300.dp, 500.dp)
                    .testTag("pinch_test_box")
                    .detectTwoFingerPinchZoom(
                        onPinchStart = { c ->
                            pinchStarted = true
                            pinchState.startPinch(c, 100f)
                        },
                        onTransform = { prev, curr, z ->
                            pinchState.stepPinch(prev, curr, z)
                            latestScale = pinchState.previewRatio
                            latestOffset = pinchState.previewOffset
                        },
                        onPinchEnd = {
                            pinchEnded = true
                            pinchState.isPinching = false
                        }
                    )
            ) {
                items(20) {
                    Box(Modifier.fillMaxWidth().height(100.dp))
                }
            }
        }

        // Un dedo: debe deslizar LazyColumn sin activar el detector de 2 dedos
        composeRule.onNodeWithTag("pinch_test_box").performTouchInput {
            swipeUp()
        }
        composeRule.waitForIdle()
        assertFalse(pinchStarted)

        // Dos dedos separándose alrededor de (220, 320): debe ampliar desde ese centroide
        val targetCentroid = Offset(220f, 320f)
        composeRule.onNodeWithTag("pinch_test_box").performTouchInput {
            pinch(
                start0 = targetCentroid + Offset(-30f, 0f),
                end0 = targetCentroid + Offset(-90f, 0f),
                start1 = targetCentroid + Offset(30f, 0f),
                end1 = targetCentroid + Offset(90f, 0f)
            )
        }
        composeRule.waitForIdle()

        assertTrue(pinchStarted)
        assertTrue(pinchEnded)
        assertTrue(latestScale > 1.5f)
        // Verificar que (220, 320) se mantuvo estable en pantalla bajo la transformación
        val mapped = latestOffset + targetCentroid * latestScale
        assertEquals(targetCentroid.x, mapped.x, 4f)
        assertEquals(targetCentroid.y, mapped.y, 4f)

        // findLazyListFocalAnchor con límite 0 debe devolver null con seguridad
        val dummyAnchor = findLazyListFocalAnchor(
            layoutInfo = listState.layoutInfo,
            viewportPosPx = 50f,
            maxItemIndexExclusive = 0
        )
        assertEquals(null, dummyAnchor)
    }
}
