package com.arvian.jelajahkota.core.data.supabase

import com.arvian.jelajahkota.core.data.supabase.dto.EmbeddedPlacePhotoDto
import com.arvian.jelajahkota.core.data.supabase.dto.NamedRelationDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlaceDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlaceSummaryEmbedDto
import com.arvian.jelajahkota.core.data.supabase.dto.ProfileDto
import com.arvian.jelajahkota.core.data.supabase.dto.PublicProfileEmbedDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewDto
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.data.supabase.dto.VisitPlanDto
import com.arvian.jelajahkota.core.data.supabase.dto.VisitorPhotoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseMappersAndErrorTest {

    @Test
    fun `SupabaseConfig rejects blanks and placeholder values`() {
        assertFalse(SupabaseConfig("", "").isConfigured)
        assertFalse(SupabaseConfig("https://your-project-ref.supabase.co", "sb_publishable_replace_me").isConfigured)
        assertTrue(SupabaseConfig("https://demo.supabase.co", "sb_publishable_real_key_123").isConfigured)
    }

    @Test
    fun `3NF embedded DTO mappers convert joined Supabase rows accurately to domain models`() {
        val profile = ProfileDto(
            id = "uid-1",
            fullName = "Arvian Diva",
            email = "arvian@jelajahkota.id",
            city = "Kota Malang",
            avatarUrl = "https://demo.supabase.co/storage/v1/object/public/avatars/uid-1/a.jpg",
            avatarStoragePath = "uid-1/a.jpg"
        ).toDomain()
        assertEquals("Arvian Diva", profile.fullName)
        assertEquals("Kota Malang", profile.city)
        assertEquals("uid-1/a.jpg", profile.avatarStoragePath)

        val place = PlaceDto(
            id = "place_jodipan",
            cityId = "malang",
            categoryId = "cat_city",
            name = "Kampung Warna-Warni Jodipan",
            location = "Blimbing, Malang",
            city = NamedRelationDto("Kota Malang"),
            category = NamedRelationDto("Wisata Kota"),
            placePhotos = listOf(
                EmbeddedPlacePhotoDto("https://cdn.example.com/2.webp", sortOrder = 2),
                EmbeddedPlacePhotoDto("https://cdn.example.com/1.webp", sortOrder = 1)
            ),
            ticketPriceAmount = 5000,
            isPopular = true
        ).toDomain()
        assertEquals("Kota Malang", place.city)
        assertEquals("Wisata Kota", place.category)
        assertEquals(
            listOf("https://cdn.example.com/1.webp", "https://cdn.example.com/2.webp"),
            place.galleryImageUrls
        )
        assertTrue(place.imageResId != 0)

        val review = ReviewDto(
            id = "rev-1",
            placeId = "place_jodipan",
            userId = "uid-1",
            rating = 5.0,
            content = "Sangat bagus!",
            helpfulCount = 7,
            createdAt = "2026-11-24T05:00:00Z",
            updatedAt = "2026-11-24T05:10:00Z",
            author = PublicProfileEmbedDto(
                fullName = "Arvian Live",
                avatarUrl = "https://cdn.example.com/avatar_new.jpg"
            ),
            place = NamedRelationDto("Kampung Jodipan")
        ).toDomain(isHelpfulByMe = true, isReportedByMe = false)
        assertEquals("uid-1", review.userId)
        assertEquals("Arvian Live", review.authorName)
        assertEquals("https://cdn.example.com/avatar_new.jpg", review.authorAvatarUrl)
        assertEquals("Kampung Jodipan", review.placeName)
        assertTrue(review.isEdited)
        assertEquals(7, review.helpfulCount)
        assertTrue(review.isHelpfulByMe)

        val uneditedReview = ReviewDto(
            id = "rev-2",
            placeId = "place_jodipan",
            userId = "uid-1",
            rating = 4.0,
            content = "Cukup menyenangkan",
            createdAt = "2026-11-24T05:00:00Z",
            updatedAt = "2026-11-24T05:00:01Z"
        ).toDomain()
        assertFalse(uneditedReview.isEdited)
        assertEquals("Penjelajah", uneditedReview.authorName)

        val plan = VisitPlanDto(
            id = "plan-1",
            userId = "uid-1",
            placeId = "place_bromo",
            startDate = "2026-12-01",
            endDate = "2026-12-03",
            visitorCount = 4,
            notes = "Bawa jaket",
            place = PlaceSummaryEmbedDto(
                name = "Gunung Bromo",
                location = "Kab. Malang",
                imageUrl = "https://cdn.example.com/bromo.webp"
            )
        ).toDomain()
        assertEquals("Gunung Bromo", plan.placeName)
        assertEquals("Kab. Malang", plan.placeLocation)
        assertEquals("https://cdn.example.com/bromo.webp", plan.imageUrl)
        assertEquals(3, plan.durationDays)
        assertEquals(4, plan.visitorCount)

        val photo = VisitorPhotoDto(
            id = "photo-1",
            placeId = "place_jodipan",
            userId = "uid-1",
            storagePath = "uid-1/place_jodipan/a.jpg",
            imageUrl = "https://cdn.example.com/a.jpg",
            caption = "Pagi cerah",
            createdAt = "2026-11-24T05:00:00Z",
            updatedAt = "2026-11-24T06:00:00Z",
            author = PublicProfileEmbedDto("Arvian Live", "https://cdn.example.com/avatar_new.jpg")
        ).toDomain()
        assertEquals("Arvian Live", photo.uploaderName)
        assertEquals("https://cdn.example.com/avatar_new.jpg", photo.uploaderAvatarUrl)
        assertEquals("Pagi cerah", photo.caption)
        assertTrue(photo.isEdited)
    }

    @Test
    fun `extractStoragePathFromPublicUrl parses bucket path safely`() {
        val url = "https://demo.supabase.co/storage/v1/object/public/avatars/uid-1/avatar_123.jpg?t=99"
        assertEquals("uid-1/avatar_123.jpg", SupabaseMappers.extractStoragePathFromPublicUrl(url, "avatars"))
        assertNull(SupabaseMappers.extractStoragePathFromPublicUrl(url, "visitor-photos"))
        assertNull(SupabaseMappers.extractStoragePathFromPublicUrl(null, "avatars"))
    }

    @Test
    fun `SupabaseErrorMapper distinguishes JWT expired from OTP expired and maps SQL codes`() {
        val creds = SupabaseErrorMapper.toUserMessage(RuntimeException("Invalid login credentials"))
        assertTrue(creds.contains("Email atau kata sandi salah"))

        val rls = SupabaseErrorMapper.toUserMessage(RuntimeException("new row violates row-level security policy (42501)"))
        assertTrue(rls.contains("tidak memiliki izin"))

        val network = SupabaseErrorMapper.toUserMessage(RuntimeException("Unable to resolve host"))
        assertTrue(network.contains("Koneksi internet"))

        val jwtExpired = SupabaseErrorMapper.toUserMessage(RuntimeException("JWT expired (401)"))
        assertTrue(jwtExpired.contains("Sesi login Anda telah berakhir"))

        val otpExpired = SupabaseErrorMapper.toUserMessage(RuntimeException("Token has expired or is invalid OTP"))
        assertTrue(otpExpired.contains("Kode verifikasi tidak valid"))

        val unique = SupabaseErrorMapper.toUserMessage(
            RuntimeException("duplicate key value violates unique constraint (23505)"),
            duplicateMessage = "Anda sudah pernah mengulas destinasi ini."
        )
        assertEquals("Anda sudah pernah mengulas destinasi ini.", unique)

        val check = SupabaseErrorMapper.toUserMessage(RuntimeException("violates check constraint (23514)"))
        assertTrue(check.contains("tidak valid"))

        val fk = SupabaseErrorMapper.toUserMessage(RuntimeException("violates foreign key constraint (23503)"))
        assertTrue(fk.contains("tidak ditemukan"))
    }
}
