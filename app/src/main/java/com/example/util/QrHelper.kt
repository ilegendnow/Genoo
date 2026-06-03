package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.entity.StudentEntity
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.File
import java.io.FileOutputStream

object QrHelper {

    fun generateQRCode(content: String, width: Int = 400, height: Int = 400): Bitmap {
        val bitMatrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }

    /**
     * Generates a fully compiled elegant digital membership card containing:
     * Student photo/placeholder, Student details, and the QR code!
     */
    fun createMembershipCardImage(context: Context, student: StudentEntity, courseNames: String): Bitmap {
        val width = 600
        val height = 400
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw elegant gradient/card background
        val bgPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#1B2A4A") // Premium high contrast dark blue
        }
        val cardRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(cardRect, 24f, 24f, bgPaint)

        // Draw card accents (modern asymmetrical layout lines)
        val accentPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#1E88E5") // Bright blue accent
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRoundRect(cardRect, 24f, 24f, accentPaint)

        val accentFillPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#121b30")
        }
        canvas.drawRoundRect(20f, 20f, width - 20f, height - 20f, 16f, 16f, accentFillPaint)

        // Paints for texts
        val titlePaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#FFD700") // Gold title text
            textSize = 28f
            textAlign = Paint.Align.RIGHT
            isFakeBoldText = true
        }

        val namePaint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            textSize = 26f
            textAlign = Paint.Align.RIGHT
            isFakeBoldText = true
        }

        val detailsPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#B0BEC5")
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }

        val footerPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#78909C")
            textSize = 14f
            textAlign = Paint.Align.CENTER
        }

        // Draw Arabic texts (Right-aligned, supporting Egyptian layouts)
        val textRightX = width.toFloat() - 40f
        canvas.drawText("جينو للحضور - بطاقة العضوية", textRightX, 60f, titlePaint)
        canvas.drawText("الاسم: ${student.fullName}", textRightX, 130f, namePaint)
        canvas.drawText("رقم العضوية: ${student.membershipId}", textRightX, 180f, detailsPaint)
        canvas.drawText("الهاتف: ${student.phoneNumber}", textRightX, 220f, detailsPaint)
        
        val truncatedCourses = if (courseNames.length > 30) courseNames.take(28) + "..." else courseNames
        canvas.drawText("المسار: $truncatedCourses", textRightX, 260f, detailsPaint)

        // Draw static subtitle footer
        canvas.drawText("Developed by Mohamed Darwish", width.toFloat() / 2f, height.toFloat() - 30f, footerPaint)

        // Generate and draw QR Code onto the membership card
        try {
            val qrBitmap = generateQRCode(student.membershipId, 160, 160)
            
            // Draw a white background under QR to ensure high contrast scan rates
            val qrBgPaint = Paint().apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            val qrRect = RectF(40f, 100f, 200f, 260f)
            canvas.drawRoundRect(qrRect, 12f, 12f, qrBgPaint)

            // Draw QR code image
            canvas.drawBitmap(qrBitmap, 40f, 100f, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return bitmap
    }

    /**
     * Saves the membership card bitmap inside local cache and returns its shareable Uri.
     */
    fun saveCardToCache(context: Context, bitmap: Bitmap, fileName: String): Uri? {
        return try {
            val cachePath = File(context.cacheDir, "images")
            cachePath.mkdirs()
            val file = File(cachePath, "$fileName.png")
            val stream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.close()

            FileProvider.getUriForFile(
                context,
                "com.aistudio.genoattendance.qpldkf.fileprovider",
                file
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Share the generated Membership Card image and message directly with WhatsApp.
     */
    fun shareMembershipCard(
        context: Context,
        student: StudentEntity,
        courseNames: String,
        imageUri: Uri
    ) {
        val arabicMessage = """
            أهلاً بك يا ${student.fullName}
            
            لقد تم تسجيلك بنجاح في تطبيق "جينو للحضور".
            
            رقم العضوية الخاص بك:
            ${student.membershipId}
            
            الدورات التدريبية المشمولة:
            $courseNames
            
            برجاء حفظ بطاقة العضوية المرفقة وإبراز كود الـ QR عند حضورك للمحاضرة.
            
            تمنياتنا لك بالتوفيق والنجاح!
        """.trimIndent()

        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(android.content.Intent.EXTRA_TEXT, arabicMessage)
                putExtra(android.content.Intent.EXTRA_STREAM, imageUri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                
                // Format phone Egyptian styles for target JID
                var rawPhone = student.phoneNumber.trim()
                if (rawPhone.startsWith("0")) {
                    rawPhone = "2$rawPhone"
                }
                if (!rawPhone.startsWith("+") && !rawPhone.startsWith("2")) {
                    rawPhone = "20$rawPhone"
                }
                val cleanPhone = rawPhone.replace("+", "").replace(" ", "").replace("-", "")
                
                putExtra("jid", "$cleanPhone@s.whatsapp.net")
                `package` = "com.whatsapp"
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            // Fallback for Business WhatsApp
            try {
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_TEXT, arabicMessage)
                    putExtra(android.content.Intent.EXTRA_STREAM, imageUri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    
                    var rawPhone = student.phoneNumber.trim()
                    if (rawPhone.startsWith("0")) {
                        rawPhone = "2$rawPhone"
                    }
                    if (!rawPhone.startsWith("+") && !rawPhone.startsWith("2")) {
                        rawPhone = "20$rawPhone"
                    }
                    val cleanPhone = rawPhone.replace("+", "").replace(" ", "").replace("-", "")
                    
                    putExtra("jid", "$cleanPhone@s.whatsapp.net")
                    `package` = "com.whatsapp.w4b"
                }
                context.startActivity(intent)
            } catch (ex: Exception) {
                // Secondary general chooser fallback
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_TEXT, arabicMessage)
                    putExtra(android.content.Intent.EXTRA_STREAM, imageUri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(android.content.Intent.createChooser(intent, "جينو للحضور - مشاركة بطاقة الطالب"))
            }
        }
    }
}
