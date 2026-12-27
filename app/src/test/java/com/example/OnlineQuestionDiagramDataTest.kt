package com.example

import com.example.data.remote.OnlineQuestionV2Dto
import com.example.presentation.screens.student.isSupportedVectorDiagram
import com.example.presentation.screens.student.safeDiagramElements
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineQuestionDiagramDataTest {
    @Test
    fun decodesNormalizedVectorDiagramWithoutMedia() {
        val dto = Json { ignoreUnknownKeys = true }.decodeFromString<OnlineQuestionV2Dto>(
            """{"question_id":"q8","question_number":8,"question_type":"MCQ","prompt":"رسم","max_score":2,"diagram_data":{"version":1,"coordinate_space":"normalized","background":"#FFFFFF","elements":[{"type":"rect","x":0.3,"y":0.2,"width":0.2,"height":0.3,"stroke":"#000000","fill":"#FFFFFF"}]}}"""
        )
        assertNotNull(dto.diagramData)
        assertEquals("normalized", dto.diagramData!!["coordinate_space"]?.toString()?.trim('"'))
        assertEquals(1, dto.diagramData!!["elements"]?.jsonArray?.size)
        assertEquals(0, dto.media.size)
        assertTrue(dto.diagramData!!.isSupportedVectorDiagram())
    }

    @Test
    fun malformedElementsAreIgnoredInsteadOfCrashingRendering() {
        val diagram = buildJsonObject {
            put("version", 1)
            put("coordinate_space", "normalized")
            put("elements", buildJsonArray {
                add(buildJsonObject { put("type", "rect") })
                add(kotlinx.serialization.json.JsonPrimitive("not-an-object"))
                addJsonNull()
            })
        }

        assertEquals(1, diagram.safeDiagramElements().size)
        assertTrue(diagram.isSupportedVectorDiagram())
    }

    @Test
    fun unsupportedDiagramContractIsSafelyRejected() {
        val diagram = buildJsonObject {
            put("version", 2)
            put("coordinate_space", "pixels")
            put("elements", buildJsonArray { add(buildJsonObject { put("type", "circle") }) })
        }

        assertFalse(diagram.isSupportedVectorDiagram())
        assertEquals(1, diagram.safeDiagramElements().size)
    }

    @Test
    fun malformedElementsContainerReturnsEmptyList() {
        val diagram = buildJsonObject { put("elements", "invalid") }
        assertTrue(diagram.safeDiagramElements().isEmpty())
    }
}
