package com.example.booking

import com.example.data.remote.DishInputDto
import com.example.domain.booking.MenuDish
import com.example.domain.booking.UploadedPicture
import com.example.feature.booking.webPicture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same addresses as Pu's uploadedPicture.test.ts. */
class UploadedPictureTest {
    private val path = "/api/menu-pictures/0123456789abcdef01234567/menu.webp?rim=1017&of=1365&has=flour,egg_raw"

    @Test
    fun `the address carries all that the dish needs to open`() {
        val own = UploadedPicture.read(path)!!
        assertEquals(UploadedPicture("0123456789abcdef01234567", 1017, 1365, pours = false, has = listOf("flour", "egg_raw")), own)
        assertEquals(path, own.path)
        assertEquals("/api/menu-pictures/0123456789abcdef01234567/menu.webp?rim=900&of=1365&pours=1", own.copy(rim = 900, pours = true, has = emptyList()).path)
    }

    @Test
    fun `anything else is no uploaded picture`() {
        for (other in listOf(null, "", "/assets/dishes/cutouts/asam_laksa.webp", "https://example.com$path", path.replace("rim=1017", "rim=1360"), path.replace("&of=1365", ""))) {
            assertNull(other, UploadedPicture.read(other))
        }
    }

    @Test
    fun `it is sent with the dish, poured for a drink, and the others send none`() {
        val dish = MenuDish("x", nameEn = "X", nameBm = "X", price = 9.0, category = "lunch", image = path)
        assertEquals(path, DishInputDto.from(dish).image)
        assertEquals(path.replace("&has", "&pours=1&has"), DishInputDto.from(dish.copy(category = MenuDish.DRINKS)).image)
        assertNull(DishInputDto.from(dish.copy(image = "/assets/dishes/cutouts/asam_laksa.webp")).image)
    }

    @Test
    fun `its address on the website does not change with the version of the app`() {
        assertEquals("https://wawasanhub.vercel.app$path", webPicture(path, 57))
    }
}
