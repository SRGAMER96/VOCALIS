package com.example.data.model

enum class VoiceGender(val label: String) {
    FEMALE("Female"),
    MALE("Male"),
    NEUTRAL("Neutral")
}

data class VoiceProfile(
    val id: String,
    val name: String,
    val gender: VoiceGender,
    val primaryTone: String,
    val tags: List<String>,
    val description: String,
    val samplePhrase: String
)

enum class StylePreset(
    val label: String,
    val directionPrompt: String
) {
    NARRATION(
        label = "Narration",
        directionPrompt = "Speak as a poised, articulate documentary narrator with steady pacing and rich clarity."
    ),
    ADVERTISEMENT(
        label = "Advertisement",
        directionPrompt = "Deliver with upbeat, persuasive commercial energy, crisp emphasis on key benefits, and warm confidence."
    ),
    PODCAST(
        label = "Podcast",
        directionPrompt = "Speak in a relaxed, conversational studio podcast tone with natural curiosity and authentic rhythm."
    ),
    AUDIOBOOK(
        label = "Audiobook",
        directionPrompt = "Read with expressive literary storytelling, subtle character warmth, and immersive dramatic pacing."
    ),
    NEWS(
        label = "News",
        directionPrompt = "Deliver as an authoritative broadcast anchor with crisp diction, neutral poise, and clear cadence."
    ),
    STORYTELLING(
        label = "Storytelling",
        directionPrompt = "Speak with cinematic wonder, dynamic emotional arcs, and vivid descriptive phrasing."
    ),
    MEDITATION(
        label = "Meditation",
        directionPrompt = "Speak softly in a calm, soothing, unhurried breathy cadence designed for deep relaxation."
    )
}

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeName: String
)

data class SampleScript(
    val id: String,
    val title: String,
    val category: String,
    val script: String,
    val voiceId: String,
    val secondaryVoiceId: String?,
    val isMultiSpeaker: Boolean,
    val stylePreset: StylePreset,
    val customDirection: String,
    val languageCode: String
)

enum class AudioExportFormat(val label: String, val extension: String, val mimeType: String) {
    WAV("WAV (Lossless PCM)", "wav", "audio/wav"),
    MP3("MP3 (Compressed)", "mp3", "audio/mpeg")
}

enum class ExportQuality(
    val label: String,
    val wavSampleRate: Int,
    val mp3BitrateKbps: Int
) {
    STANDARD("Standard (16kHz / 128kbps)", 16000, 128),
    STUDIO("Studio (24kHz / 192kbps)", 24000, 192),
    MASTER("Master (48kHz / 320kbps)", 48000, 320)
}

enum class AppThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Daylight Studio"),
    SYSTEM("Follow System")
}

enum class TtsModelOption(val modelId: String, val displayName: String, val badge: String) {
    GEMINI_3_1_FLASH_TTS(
        modelId = "gemini-3.1-flash-tts-preview",
        displayName = "Gemini 3.1 Flash TTS",
        badge = "Default • Fast"
    ),
    GEMINI_2_5_FLASH_TTS(
        modelId = "gemini-2.5-flash-preview-tts",
        displayName = "Gemini 2.5 Flash TTS",
        badge = "Custom Key • Reliable"
    ),
    GEMINI_2_5_PRO_TTS(
        modelId = "gemini-2.5-pro-preview-tts",
        displayName = "Gemini 2.5 Pro TTS",
        badge = "Custom Key • Pro"
    )
}

object VoiceCatalog {
    val allVoices: List<VoiceProfile> = listOf(
        VoiceProfile(
            id = "Zephyr",
            name = "Zephyr",
            gender = VoiceGender.FEMALE,
            primaryTone = "Bright",
            tags = listOf("bright", "energetic", "clear"),
            description = "Crisp, sunlit delivery ideal for explainers and upbeat intros.",
            samplePhrase = "Welcome to Vocalis Studio. Let's bring your next story to life with crystal clarity."
        ),
        VoiceProfile(
            id = "Puck",
            name = "Puck",
            gender = VoiceGender.MALE,
            primaryTone = "Upbeat",
            tags = listOf("energetic", "playful", "bright"),
            description = "Lively and expressive voice built for ads, gaming, and banter.",
            samplePhrase = "Ready in three, two, one! Every word lands with punchy studio energy."
        ),
        VoiceProfile(
            id = "Charon",
            name = "Charon",
            gender = VoiceGender.MALE,
            primaryTone = "Informative",
            tags = listOf("deep", "calm", "authoritative"),
            description = "Grounded, measured tone suited for documentaries and briefings.",
            samplePhrase = "Beneath the surface of every great broadcast lies deliberate pacing and quiet authority."
        ),
        VoiceProfile(
            id = "Kore",
            name = "Kore",
            gender = VoiceGender.FEMALE,
            primaryTone = "Firm",
            tags = listOf("clear", "warm", "confident"),
            description = "Focused, modern studio voice with balanced presence and poise.",
            samplePhrase = "Precision audio direction turns a simple script into an unforgettable listening experience."
        ),
        VoiceProfile(
            id = "Fenrir",
            name = "Fenrir",
            gender = VoiceGender.MALE,
            primaryTone = "Excitable",
            tags = listOf("energetic", "deep", "bold"),
            description = "High-impact vocal presence for trailers, sports, and promos.",
            samplePhrase = "This is the moment everything changes. Turn up the volume and feel the momentum."
        ),
        VoiceProfile(
            id = "Leda",
            name = "Leda",
            gender = VoiceGender.FEMALE,
            primaryTone = "Youthful",
            tags = listOf("bright", "warm", "friendly"),
            description = "Fresh, approachable timbre great for social reels and tutorials.",
            samplePhrase = "Hey there! Today we are exploring how expressive voiceovers shape modern media."
        ),
        VoiceProfile(
            id = "Orus",
            name = "Orus",
            gender = VoiceGender.MALE,
            primaryTone = "Firm",
            tags = listOf("deep", "clear", "authoritative"),
            description = "Steady baritone built for corporate narration and news reads.",
            samplePhrase = "Clear communication starts with a steady voice and intentional emphasis on every line."
        ),
        VoiceProfile(
            id = "Aoede",
            name = "Aoede",
            gender = VoiceGender.FEMALE,
            primaryTone = "Breezy",
            tags = listOf("calm", "smooth", "warm"),
            description = "Effortless, lyrical flow suited for lifestyle podcasts and fiction.",
            samplePhrase = "Slow down for a moment, take a breath, and let the story unfold naturally."
        ),
        VoiceProfile(
            id = "Callirrhoe",
            name = "Callirrhoe",
            gender = VoiceGender.FEMALE,
            primaryTone = "Easy-going",
            tags = listOf("warm", "calm", "conversational"),
            description = "Relaxed conversational voice for long-form podcasts and guides.",
            samplePhrase = "It feels like sitting across the mic from a friend who always knows the best story."
        ),
        VoiceProfile(
            id = "Autonoe",
            name = "Autonoe",
            gender = VoiceGender.FEMALE,
            primaryTone = "Bright",
            tags = listOf("bright", "clear", "energetic"),
            description = "Articulate and vibrant presence for product launches and learning.",
            samplePhrase = "Discover faster workflows, cleaner takes, and studio control right in your pocket."
        ),
        VoiceProfile(
            id = "Enceladus",
            name = "Enceladus",
            gender = VoiceGender.MALE,
            primaryTone = "Breathy",
            tags = listOf("calm", "soft", "intimate"),
            description = "Soft-spoken, close-mic texture tailored for meditation and ASMR.",
            samplePhrase = "Close your eyes, release the tension in your shoulders, and breathe in slowly."
        ),
        VoiceProfile(
            id = "Iapetus",
            name = "Iapetus",
            gender = VoiceGender.MALE,
            primaryTone = "Clear",
            tags = listOf("clear", "informative", "calm"),
            description = "Transparent, uncolored articulation ideal for technical narration.",
            samplePhrase = "Step one: parse the script into balanced segments for seamless acoustic continuity."
        ),
        VoiceProfile(
            id = "Umbriel",
            name = "Umbriel",
            gender = VoiceGender.NEUTRAL,
            primaryTone = "Easy-going",
            tags = listOf("calm", "smooth", "warm"),
            description = "Balanced, unhurried tone adaptable across podcasts and audiobooks.",
            samplePhrase = "Every pause carries meaning when you give the listener room to reflect."
        ),
        VoiceProfile(
            id = "Algieba",
            name = "Algieba",
            gender = VoiceGender.MALE,
            primaryTone = "Smooth",
            tags = listOf("smooth", "warm", "deep"),
            description = "Velvety late-night radio feel for storytelling and luxury spots.",
            samplePhrase = "Crafted with precision and warmth, designed to linger long after the final note."
        ),
        VoiceProfile(
            id = "Despina",
            name = "Despina",
            gender = VoiceGender.FEMALE,
            primaryTone = "Smooth",
            tags = listOf("smooth", "calm", "warm"),
            description = "Polished, silky timbre suited for audiobooks and brand films.",
            samplePhrase = "Across quiet horizons and distant cities, a single voice connects every scene."
        ),
        VoiceProfile(
            id = "Erinome",
            name = "Erinome",
            gender = VoiceGender.FEMALE,
            primaryTone = "Clear",
            tags = listOf("clear", "informative", "bright"),
            description = "Clean, high-intelligibility read for e-learning and announcements.",
            samplePhrase = "Attention to detail ensures every technical term and name is pronounced cleanly."
        ),
        VoiceProfile(
            id = "Algenib",
            name = "Algenib",
            gender = VoiceGender.MALE,
            primaryTone = "Gravelly",
            tags = listOf("deep", "gravelly", "bold"),
            description = "Textured, cinematic rasp for dramatic trailers and character roles.",
            samplePhrase = "Some legends aren't written in books—they're whispered in the dark."
        ),
        VoiceProfile(
            id = "Rasalgethi",
            name = "Rasalgethi",
            gender = VoiceGender.MALE,
            primaryTone = "Informative",
            tags = listOf("clear", "informative", "calm"),
            description = "Measured editorial cadence for science, history, and journalism.",
            samplePhrase = "New findings reveal how acoustic rhythm shapes attention and memory retention."
        ),
        VoiceProfile(
            id = "Laomedeia",
            name = "Laomedeia",
            gender = VoiceGender.FEMALE,
            primaryTone = "Upbeat",
            tags = listOf("energetic", "bright", "friendly"),
            description = "Sparkling, optimistic tone for promos and creator intros.",
            samplePhrase = "Big ideas deserve an unforgettable voice—let's record your favorite take now!"
        ),
        VoiceProfile(
            id = "Achernar",
            name = "Achernar",
            gender = VoiceGender.FEMALE,
            primaryTone = "Soft",
            tags = listOf("calm", "soft", "warm"),
            description = "Gentle, comforting delivery for sleep stories and wellness.",
            samplePhrase = "Let the evening settle quietly around you as each breath grows calmer."
        ),
        VoiceProfile(
            id = "Alnilam",
            name = "Alnilam",
            gender = VoiceGender.MALE,
            primaryTone = "Firm",
            tags = listOf("deep", "confident", "clear"),
            description = "Commanding midrange voice for keynotes and documentary anchors.",
            samplePhrase = "Stand out from the noise with studio-grade clarity across every channel."
        ),
        VoiceProfile(
            id = "Schedar",
            name = "Schedar",
            gender = VoiceGender.NEUTRAL,
            primaryTone = "Even",
            tags = listOf("calm", "clear", "informative"),
            description = "Neutral, level-headed pacing ideal for instructional modules.",
            samplePhrase = "Consistent volume and steady phrasing make complex topics effortless to follow."
        ),
        VoiceProfile(
            id = "Gacrux",
            name = "Gacrux",
            gender = VoiceGender.FEMALE,
            primaryTone = "Mature",
            tags = listOf("warm", "deep", "authoritative"),
            description = "Seasoned, resonant voice with gravitas for prestige narration.",
            samplePhrase = "Decades of craft live inside every pause, inflection, and quiet breath."
        ),
        VoiceProfile(
            id = "Pulcherrima",
            name = "Pulcherrima",
            gender = VoiceGender.FEMALE,
            primaryTone = "Forward",
            tags = listOf("energetic", "clear", "confident"),
            description = "Present, front-of-mix voice that cuts cleanly through music beds.",
            samplePhrase = "Bold, direct, and unmistakable—built to command attention from the first syllable."
        ),
        VoiceProfile(
            id = "Achird",
            name = "Achird",
            gender = VoiceGender.MALE,
            primaryTone = "Friendly",
            tags = listOf("warm", "friendly", "conversational"),
            description = "Welcoming neighborly tone for explainers, apps, and host reads.",
            samplePhrase = "Glad you're here! Let's walk through the setup together step by step."
        ),
        VoiceProfile(
            id = "Zubenelgenubi",
            name = "Zubenelgenubi",
            gender = VoiceGender.MALE,
            primaryTone = "Casual",
            tags = listOf("conversational", "calm", "warm"),
            description = "Unscripted, natural podcast vibe for dialogue and commentary.",
            samplePhrase = "Honestly, once you hear how clean that transition sounds, there's no going back."
        ),
        VoiceProfile(
            id = "Vindemiatrix",
            name = "Vindemiatrix",
            gender = VoiceGender.FEMALE,
            primaryTone = "Gentle",
            tags = listOf("calm", "soft", "smooth"),
            description = "Warm, empathetic voice for poetry, memoirs, and mindfulness.",
            samplePhrase = "There is a quiet beauty in taking your time and speaking straight from the heart."
        ),
        VoiceProfile(
            id = "Sadachbia",
            name = "Sadachbia",
            gender = VoiceGender.MALE,
            primaryTone = "Lively",
            tags = listOf("energetic", "bright", "conversational"),
            description = "Animated, charismatic host tone for reviews and entertainment.",
            samplePhrase = "Wait until you hear take two—this pacing brings the whole scene alive!"
        ),
        VoiceProfile(
            id = "Sadaltager",
            name = "Sadaltager",
            gender = VoiceGender.MALE,
            primaryTone = "Knowledgeable",
            tags = listOf("informative", "warm", "clear"),
            description = "Insightful professor/mentor voice for deep-dive educational tracks.",
            samplePhrase = "Understanding the why behind every pause makes your narration far more persuasive."
        ),
        VoiceProfile(
            id = "Sulafat",
            name = "Sulafat",
            gender = VoiceGender.FEMALE,
            primaryTone = "Warm",
            tags = listOf("warm", "smooth", "calm"),
            description = "Rich, embracing tone ideal for brand storytelling and audiobooks.",
            samplePhrase = "Every voice carries a world of emotion when shaped with care and intention."
        )
    )

    val filterTags: List<String> = listOf(
        "All", "Deep", "Warm", "Energetic", "Calm", "Clear", "Smooth", "Bright"
    )

    val languages: List<LanguageOption> = listOf(
        LanguageOption("auto", "Auto-Detect", "Auto"),
        LanguageOption("en-US", "English", "English"),
        LanguageOption("bn-BD", "Bangla", "বাংলা"),
        LanguageOption("hi-IN", "Hindi", "हिन्दी"),
        LanguageOption("es-ES", "Spanish", "Español"),
        LanguageOption("fr-FR", "French", "Français"),
        LanguageOption("de-DE", "German", "Deutsch"),
        LanguageOption("ja-JP", "Japanese", "日本語"),
        LanguageOption("ar-XA", "Arabic", "العربية"),
        LanguageOption("pt-BR", "Portuguese", "Português")
    )

    val sampleScripts: List<SampleScript> = listOf(
        SampleScript(
            id = "doc_cosmos",
            title = "Documentary Narration",
            category = "Narration",
            script = "Far beyond the familiar glow of city lights, *silence* has its own architecture. [pause:1.0s] For centuries, explorers mapped the oceans by starlight—guided only by patience, curiosity, and the rhythm of the tide.",
            voiceId = "Charon",
            secondaryVoiceId = null,
            isMultiSpeaker = false,
            stylePreset = StylePreset.NARRATION,
            customDirection = "Calm documentary narrator with cinematic wonder and deliberate pauses",
            languageCode = "en-US"
        ),
        SampleScript(
            id = "ad_launch",
            title = "Product Launch Ad",
            category = "Advertisement",
            script = "Meet the *all-new* studio microphone built for creators on the move! [pause:0.5s] Zero clutter, broadcast warmth, and instant clarity—wherever inspiration strikes.",
            voiceId = "Puck",
            secondaryVoiceId = null,
            isMultiSpeaker = false,
            stylePreset = StylePreset.ADVERTISEMENT,
            customDirection = "Excited, punchy modern ad read with crisp emphasis",
            languageCode = "en-US"
        ),
        SampleScript(
            id = "podcast_bn_en",
            title = "Bangla–English Podcast",
            category = "Multi-Speaker",
            script = "Speaker1: স্বাগতম আমাদের আজকের পডকাস্টে! আজ আমরা কথা বলব ক্রিয়েটিভ এআই ভয়েসওভার নিয়ে।\nSpeaker2: Thanks for having me! Honestly, hearing natural Bangla and English side by side in one studio take feels magical.",
            voiceId = "Sulafat",
            secondaryVoiceId = "Achird",
            isMultiSpeaker = true,
            stylePreset = StylePreset.PODCAST,
            customDirection = "Warm, natural conversational podcast co-hosts",
            languageCode = "auto"
        ),
        SampleScript(
            id = "hindi_meditation",
            title = "Hindi Guided Meditation",
            category = "Meditation",
            script = "एक गहरी और शांत सांस लें। [pause:2.0s] अपने मन के सारे विचारों को धीरे-धीरे जाने दें, और इस पल की शांति को *महसूस* करें।",
            voiceId = "Achernar",
            secondaryVoiceId = null,
            isMultiSpeaker = false,
            stylePreset = StylePreset.MEDITATION,
            customDirection = "Soft, slow, soothing whisper-calm meditation guide",
            languageCode = "hi-IN"
        )
    )

    fun findById(id: String): VoiceProfile =
        allVoices.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: allVoices.first()
}
