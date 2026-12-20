package com.example

import com.example.core.components.createStudentCode128BitMatrix
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StudentAttendanceBarcodeContractTest {

    @Test
    fun familyBarcodeUsesTheExactTeacherAttendanceCode128Payload() {
        val teacherAttendanceCode = "ST-00020"
        val matrix = createStudentCode128BitMatrix(teacherAttendanceCode)

        assertNotNull("A linked teacher attendance code must produce a barcode.", matrix)
        requireNotNull(matrix)
        assertEquals(500, matrix.width)
        assertEquals(180, matrix.height)

        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                pixels[y * matrix.width + x] =
                    if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }

        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals("The teacher scanner must receive the same linked student code.", teacherAttendanceCode, decoded)
    }

    @Test
    fun blankStudentCodeDoesNotProduceAnAttendanceBarcode() {
        assertNull(createStudentCode128BitMatrix("   "))
    }
}
