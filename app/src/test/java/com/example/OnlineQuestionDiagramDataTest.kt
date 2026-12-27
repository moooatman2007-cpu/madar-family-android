package com.example

import com.example.data.remote.OnlineQuestionV2Dto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
    }
}