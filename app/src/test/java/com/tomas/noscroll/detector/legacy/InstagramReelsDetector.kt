package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.
// EN: Reference implementation of the previous engine for synthetic tests; not included in the APK.

class InstagramReelsDetector : ScoringDetector() {
    override val packageName = "com.instagram.android"
    override val playerIds = setOf(
        "clips_viewer_view_pager", "clips_viewer_recycler_view", "clips_viewer_root",
        "clips_viewer_container",
    )
    // Umbral 9: contenedor 5 + contexto Reel o Audio 2 + al menos 2 controles.
    // Like + Comment + Share = 3: ni siquiera con un contenedor llegan a 9.
    // EN: Threshold 9: container 5 + Reel or Audio context 2 + at least 2 controls. Like + Comment
    // + Share = 3: even with a container, they do not reach 9.
    override val rules = listOf(
        // Estructura observada en Instagram 457: el título es hermano del pager.
        // Estos componentes específicos están DENTRO del reproductor, incluso
        // cuando el Reel no tiene atribución de audio. No se baja el umbral.
        // EN: Structure observed in Instagram 457: the title is a sibling of the pager. These
        // specific components are INSIDE the player even when the Reel has no audio attribution.
        // The threshold is not lowered.
        SignalRule("REELS_CONTEXT", 2, setOf("reel", "reels"),
            setOf("clips_viewer_title", "clips_media_component", "clips_video_container")),
        SignalRule("LIKE_CONTROL", 1, setOf("like", "me gusta"),
            setOf("clips_viewer_like_button", "like_button"), control = true),
        SignalRule("COMMENTS_CONTROL", 1, setOf("comment", "comments", "comentar", "comentarios"),
            setOf("clips_viewer_comment_button", "comment_button"), control = true),
        SignalRule("SHARE_CONTROL", 1, setOf("share", "compartir", "send", "enviar"),
            setOf("clips_viewer_share_button", "direct_share_button"), control = true),
        SignalRule("REEL_AUDIO", 2, setOf("audio", "original audio", "audio original"),
            setOf("clips_viewer_audio_attribution", "clips_viewer_music_attribution")),
    )
}
