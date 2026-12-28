package com.example.data.repository

import com.example.domain.model.NotificationDestination
import com.example.domain.model.NotificationType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class MadarNotificationActivityMappingTest {

    @Test
    fun publishedQuestionExamUsesItsOwnStudentDestination() {
        val (type, destination) = MadarDtoMappers.mapNotificationType(
            "EXAM_CREATED",
            buildJsonObject {
                put("activity_engine", "ONLINE_ASSESSMENT_V2")
                put("activity_type", "EXAM")
                put("destination", "ONLINE_EXAMS")
            },
        )

        assertEquals(NotificationType.EXAM, type)
        assertEquals(NotificationDestination.ONLINE_EXAMS, destination)
    }

    @Test
    fun publishedQuestionRecitationUsesItsOwnStudentDestination() {
        val (type, destination) = MadarDtoMappers.mapNotificationType(
            "RECITATION_RECORDED",
            buildJsonObject {
                put("activity_engine", "ONLINE_ASSESSMENT_V2")
                put("activity_type", "RECITATION")
                put("destination", "ONLINE_RECITATIONS")
            },
        )

        assertEquals(NotificationType.RECITATION, type)
        assertEquals(NotificationDestination.ONLINE_RECITATIONS, destination)
    }

    @Test
    fun existingAudioRecitationNotificationsKeepTheirLegacyMapping() {
        val (type, destination) = MadarDtoMappers.mapNotificationType("RECITATION_RECORDED")

        assertEquals(NotificationType.RESULT, type)
        assertEquals(NotificationDestination.EXAMS, destination)
    }
}
