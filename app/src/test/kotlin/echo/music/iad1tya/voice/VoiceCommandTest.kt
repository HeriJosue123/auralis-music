package echo.music.iad1tya.voice

import android.provider.MediaStore.Audio
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandTest {
  private val playlist = Audio.Playlists.ENTRY_CONTENT_TYPE
  private val artist = Audio.Artists.ENTRY_CONTENT_TYPE
  private val album = Audio.Albums.ENTRY_CONTENT_TYPE
  private val song = Audio.Media.ENTRY_CONTENT_TYPE

  private fun check(said: String, query: String, focus: String? = null) =
    assertEquals(said, VoiceCommand(query, focus), VoiceCommand.parse(said))

  @Test
  fun theVerbIsNotPartOfTheSong() {
    check("La Boca Remix", "La Boca Remix")
    check("Poné La Boca Remix", "La Boca Remix")
    check("ponme La Boca Remix por favor", "La Boca Remix")
    check("Oye Auralis, reproduce Tutu".replace(",", ""), "Tutu")
    check("quiero escuchar Tattoo de Rauw Alejandro.", "Tattoo de Rauw Alejandro")
    check("Podés ponerme Tutu", "Tutu")
    check("Play Shape of You", "Shape of You")
  }

  @Test
  fun playlistsArtistsAndAlbums() {
    check("poné mi playlist de gym", "gym", playlist)
    check("pon la lista para dormir", "para dormir", playlist)
    check("reproducí la lista de reproducción de viaje", "viaje", playlist)
    check("poné algo de Camilo", "Camilo", artist)
    check("música de Los Hermanos Flores", "Los Hermanos Flores", artist)
    check("pon el álbum Un Verano Sin Ti", "Un Verano Sin Ti", album)
    check("pon la canción Tutu", "Tutu", song)
  }

  @Test
  fun titlesThatLookLikeCommandsStayWhole() {
    check("Canción del mariachi", "Canción del mariachi")
    check("La canción del mariachi", "La canción del mariachi")
    check("De música ligera", "De música ligera")
    check("Ponte bonita", "Ponte bonita")
    check("Play", "Play")
  }

  @Test
  fun anythingMeansTheSuggestedQueue() {
    check("poné música", "")
    check("pon algo", "")
  }
}
