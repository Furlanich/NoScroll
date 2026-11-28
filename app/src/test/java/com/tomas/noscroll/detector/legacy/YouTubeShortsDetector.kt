package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.
// EN: Reference implementation of the previous engine for synthetic tests; not included in the APK.

class YouTubeShortsDetector : ScoringDetector() {
    override val packageName = "com.google.android.youtube"
    override val playerIds = setOf(
        "reel_recycler", "reel_watch_fragment_root", "reel_watch_player",
        "shorts_player_container",
    )
    // Umbral 9: contenedor 5 + Shorts/Remix 2 + dos controles; o cuatro controles.
    // Shorts solo y los controles de videos normales jamás habilitan BACK sin contenedor.
    // EN: Threshold 9: container 5 + Shorts/Remix 2 + two controls; or four controls. Shorts alone
    // and ordinary video controls never authorize BACK without a container.
    override val rules = listOf(
        SignalRule("SHORTS_CONTEXT", 2, setOf("shorts"), setOf("reel_player_shorts_logo")),
        // Descripciones observadas en YouTube 21.35.442 (español), dentro de reel_recycler.
        // EN: Descriptions observed in YouTube 21.35.442 (Spanish), inside reel_recycler.
        SignalRule("LIKE_CONTROL", 1, setOf("like", "me gusta", "poner me gusta en este video"),
            setOf("like_button", "reel_like_button"), control = true),
        SignalRule("DISLIKE_CONTROL", 1, setOf("dislike", "no me gusta"),
            setOf("dislike_button", "reel_dislike_button"), control = true),
        SignalRule("COMMENTS_CONTROL", 1, setOf("comments", "comentarios", "comment"),
            setOf("reel_comment_button", "comments_button"), control = true),
        SignalRule("SHARE_CONTROL", 1, setOf("share", "compartir", "compartir este video"),
            setOf("reel_share_button", "share_button"), control = true),
        SignalRule("REMIX_CONTEXT", 2, setOf("remix", "remixar", "remezclar",
            "hacer un remix de este short con"),
            setOf("reel_remix_button")),
    )
}
