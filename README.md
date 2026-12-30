<div align="center">
  <img src="assets/banner.png" alt="Auralis Music"/>

  <p><b>Reproductor de música para Android: sin anuncios, con letras sincronizadas, descargas y todo en español.</b></p>

  <a href="https://github.com/HeriJosue123/auralis-music/releases/latest"><img src="https://img.shields.io/github/v/release/HeriJosue123/auralis-music?style=for-the-badge&label=Descargar&color=7C3AED" alt="Descargar la última versión"/></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-0EA5E9?style=for-the-badge" alt="Android 8.0 o superior"/>
</div>

<div align="center">
  <img src="Screenshots/inicio.webp" alt="Inicio" width="23%"/>
  <img src="Screenshots/reproductor.webp" alt="Reproductor" width="23%"/>
  <img src="Screenshots/buscar.webp" alt="Buscar" width="23%"/>
  <img src="Screenshots/biblioteca.webp" alt="Biblioteca" width="23%"/>
</div>

## Descargar

1. Descarga `AuralisMusic.apk` desde la [última versión](https://github.com/HeriJosue123/auralis-music/releases/latest).
2. Ábrelo en tu teléfono y permite la instalación si Android lo pide.
3. Las siguientes versiones se instalan desde la propia app: ella avisa, descarga y continúa donde se quedó si se corta el internet.

Auralis Beta se instala como una app aparte y recibe antes las novedades. Está en la [lista de versiones](https://github.com/HeriJosue123/auralis-music/releases).

## Qué puedes hacer

**Escuchar**
- Música de YouTube Music sin anuncios, también con la pantalla apagada.
- Descargar canciones, álbumes y listas para escuchar sin internet.
- Reproducir la música guardada en tu teléfono.
- Cambiar entre canción y video.
- Mezclar canciones con transiciones suaves o con el Mix (Beta), al estilo DJ.

**Letras**
- Letras sincronizadas, con varios estilos de animación.
- Traducción con IA, con una opción gratis que no pide clave.

**Sonido**
- Ecualizador, perfiles AutoEq para audífonos, reverberación y audio 8D.
- Salida bit-perfect para USB-DAC.
- FLAC y 320 kbps mediante extensiones.

**Conectar**
- Importar tus listas de Spotify.
- Escuchar juntos: la misma canción, al mismo tiempo, con tus amigos.
- Android Auto, Google Cast, Discord, Last.fm y ListenBrainz.
- Tu propio servidor Jellyfin o Navidrome.

**A tu gusto**
- Widgets, iconos, temas, vidrio líquido y modo ambiente.
- Estadísticas de lo que escuchas.
- Identificador de las canciones que suenan a tu alrededor.

## Ayuda e ideas

¿Algo falla o tienes una idea? Cuéntalo en [Issues](https://github.com/HeriJosue123/auralis-music/issues) con el modelo de tu teléfono y la versión de la app.

<details>
<summary><b>Compilar desde el código</b></summary>

Se necesita el SDK de Android y el JDK que trae Android Studio.

```bash
git clone https://github.com/HeriJosue123/auralis-music.git
cd auralis-music
./gradlew assembleUniversalGmsDebug
```

</details>

## Aviso

Auralis Music es gratis y no tiene relación con Google, YouTube ni Spotify. La app no aloja música. Si puedes, apoya a los artistas que escuchas.

---

<sub>Licencia [GNU GPL v3.0](LICENSE) · [Créditos](CREDITS.md): versión modificada de Echo Music.</sub>
