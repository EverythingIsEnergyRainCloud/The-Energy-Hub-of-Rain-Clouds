package com.example.ui.characters

import androidx.annotation.DrawableRes
import com.example.R
import kotlin.random.Random

enum class CharacterRigArchetype {
    RAIN_CLOUD_HUMAN,
    ZEUS_HOUND,
    DJ_TURNTABLIST,
    FOREST_HERBALIST,
    PINE_RANGER,
    PORCH_SONGWRITER,
    QUARTZ_TINKERER,
    MECHANIC_OUTDOORSMAN
}

enum class CharacterPose {
    IDLE_BREATHE,
    WALKING,
    POINTING_AT_UI,
    GROOVING_TO_DJ,
    WAVING_OR_PAW_TAP,
    TALKING_LIVELY
}

/**
 * Dynamic emotional & cognitive mood states driven by user activity across FlowStack.
 * Alters Rain Cloud & Zeus's head tilt, ear/tail physics, arm gestures, aura rings, and floating mood emblems.
 */
enum class CharacterMood(
    val displayLabel: String,
    val badgeSymbol: String,
    val auraColorArgb: Long,
    val cycleDurationMs: Int
) {
    CURIOUS(
        displayLabel = "Curious",
        badgeSymbol = "?",
        auraColorArgb = 0xFF00E5FF,
        cycleDurationMs = 1550
    ),
    THINKING(
        displayLabel = "Thinking",
        badgeSymbol = "⋯",
        auraColorArgb = 0xFF9D7BFF,
        cycleDurationMs = 2300
    ),
    HAPPY(
        displayLabel = "Happy",
        badgeSymbol = "☀",
        auraColorArgb = 0xFFFFD54F,
        cycleDurationMs = 1150
    ),
    EXCITED(
        displayLabel = "Excited",
        badgeSymbol = "✦",
        auraColorArgb = 0xFFFFAB00,
        cycleDurationMs = 760
    ),
    GROOVING(
        displayLabel = "Grooving",
        badgeSymbol = "♪",
        auraColorArgb = 0xFF1DE9B6,
        cycleDurationMs = 860
    ),
    ALERT(
        displayLabel = "Alert",
        badgeSymbol = "!",
        auraColorArgb = 0xFFFF6E40,
        cycleDurationMs = 980
    );

    fun nextMood(): CharacterMood {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class UiAnchorZone(
    val tabIndex: Int,
    val zoneTitle: String,
    val anchorXFraction: Float
) {
    STACKER_CANVAS(0, "Visual Workflow Canvas", 0.20f),
    OVERLOAD_RADAR(1, "Video Overload & Trend Radar", 0.36f),
    MEDIA_LAB_DECK(2, "Media Lab, Notebook & Suno", 0.52f),
    EXPLORER_PORTAL(3, "Live Web & Resource Portal", 0.50f),
    COMMUNITY_FORUM(4, "Community Q&A & Polls", 0.78f),
    DJ_PORCH_BOOTH(-1, "Quartz & Pine DJ Booth", 0.84f);

    companion object {
        fun forTab(tabIndex: Int): UiAnchorZone = entries.firstOrNull { it.tabIndex == tabIndex } ?: STACKER_CANVAS
    }
}

data class VirtualCharacterProfile(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val hometownRole: String,
    val communityContext: String,
    val physicalSpecSummary: String,
    val aiPersonaBio: String,
    val archetype: CharacterRigArchetype,
    val primaryAccentArgb: Long,
    val garmentColorArgb: Long,
    @DrawableRes val portraitDrawableRes: Int?,
    @DrawableRes val decorAssetRes: Int,
    val ttsPitch: Float,
    val ttsRate: Float,
    val isCoreExplorer: Boolean,
    val quickTapQuips: List<String>
)

data class CharacterStageInstance(
    val profile: VirtualCharacterProfile,
    val xFraction: Float,
    val facingRight: Boolean = true,
    val pose: CharacterPose = CharacterPose.IDLE_BREATHE,
    val mood: CharacterMood = CharacterMood.CURIOUS,
    val moodReason: String = "Ready to explore the studio",
    val activeSpeechBubble: String = "",
    val activeGestureCue: String = "",
    val targetUiLabel: String = "Studio Workspace",
    val interactionCount: Int = 0
)

object HotSpringsTownCast {

    val rainCloud = VirtualCharacterProfile(
        id = "rain_cloud",
        displayName = "Rain Cloud",
        shortBadge = "5'7\" • Creator",
        hometownRole = "Studio Founder & Lead Virtual Explorer",
        communityContext = "Guides web & workspace expeditions from the Quartz & Pine porch, connecting creative ideas into AI workflows.",
        physicalSpecSummary = "5'7\", 100 lbs, petite small frame, noticeably long legs, Size S shirt, Size 0 pants, Size 9 kicks",
        aiPersonaBio = "Petite 5'7\" (100lb small frame, long slender legs, size S botanical jacket, size 0 pants, size 9 cyan sneakers, indigo wide-brim hat) sharp-eyed creative strategist with tousled dark espresso hair and hazel eyes.",
        archetype = CharacterRigArchetype.RAIN_CLOUD_HUMAN,
        primaryAccentArgb = 0xFF00E5FF,
        garmentColorArgb = 0xFF0E7C86,
        portraitDrawableRes = R.drawable.img_char_rain_cloud_1794349920532,
        decorAssetRes = R.drawable.ic_decor_rain_hat,
        ttsPitch = 1.09f,
        ttsRate = 1.03f,
        isCoreExplorer = true,
        quickTapQuips = listOf(
            "Lacing up my size-9 kicks—let's trace how this UI connects!",
            "That pine breeze off the Ouachitas makes brainstorming workflow nodes way smoother.",
            "Zeus, check out this section right above us—pure creator gold!"
        )
    )

    val zeus = VirtualCharacterProfile(
        id = "zeus",
        displayName = "Zeus",
        shortBadge = "60lb Hound",
        hometownRole = "Loyal 60lb Trail Hound & Signal Scout",
        communityContext = "Town mascot and Rain Cloud's co-explorer who sniffs out emerging trends and boops key UI controls with his med-lg paws.",
        physicalSpecSummary = "60 lbs, spotted caramel-and-white hound-pointer, 1 flopped ear & 1 perked ear, LG gear, med-lg paws",
        aiPersonaBio = "Loyal 60lb spotted white-and-caramel hound-pointer dog (white forehead blaze, freckled snout, one ear flopped forward and one ear perked up, LG glowing cyan/amber harness, med-lg paws, silver bone collar translator tag). Playful, observant, and enthusiastic.",
        archetype = CharacterRigArchetype.ZEUS_HOUND,
        primaryAccentArgb = 0xFFFFB300,
        garmentColorArgb = 0xFF19A7CE,
        portraitDrawableRes = R.drawable.img_char_zeus_1794349924237,
        decorAssetRes = R.drawable.ic_decor_zeus_bone_tag,
        ttsPitch = 0.79f,
        ttsRate = 0.99f,
        isCoreExplorer = true,
        quickTapQuips = listOf(
            "One ear up, med-lg paws locked on the screen—I smell a trending topic!",
            "DJ Shortleaf's pine-porch bassline has my white-tipped tail wagging overtime!",
            "Booped that UI panel for ya, Rain Cloud! Ready for the next portal."
        )
    )

    val djShortleaf = VirtualCharacterProfile(
        id = "dj_shortleaf",
        displayName = "DJ Shortleaf",
        shortBadge = "Porch DJ",
        hometownRole = "Quartz & Pine Porch Vinyl DJ • Hot Springs, AR",
        communityContext = "Keeps the small-town forest porch grooving with warm Ouachita lo-fi vinyl sets and spots audio/rhythm hooks in content.",
        physicalSpecSummary = "Walnut studio headphones, pine-green crate digger vest, dual turntables",
        aiPersonaBio = "DJ Shortleaf ('Spin' Monroe), a laid-back, soulful vinyl & lo-fi beat DJ from a cozy pine-forest porch in Hot Springs, Arkansas. Mixes warm Southern acoustic textures, banjo-synth grooves, and creekside rhythms; talks about pacing, vibe, and audio flow.",
        archetype = CharacterRigArchetype.DJ_TURNTABLIST,
        primaryAccentArgb = 0xFF9D7BFF,
        garmentColorArgb = 0xFF2E5A44,
        portraitDrawableRes = null,
        decorAssetRes = R.drawable.ic_decor_vinyl_platter,
        ttsPitch = 0.88f,
        ttsRate = 1.02f,
        isCoreExplorer = false,
        quickTapQuips = listOf(
            "Dropping a warm Ouachita twilight lo-fi cut—92 BPM keeps the whole studio locked in.",
            "Every good webpage has a rhythm, y'all. Just gotta find where the chorus drops!",
            "Spinning fresh wax on the Quartz & Pine deck for Rain Cloud and big Zeus!"
        )
    )

    val maeveHolloway = VirtualCharacterProfile(
        id = "maeve_herbalist",
        displayName = "Maeve",
        shortBadge = "Herbalist",
        hometownRole = "Bathhouse Row Herbalist & Thermal Tea Maker",
        communityContext = "Neighborhood wellness anchor who brews sassafras tea and helps creators filter out noisy information overload.",
        physicalSpecSummary = "Sage linen wildflower apron, steaming sassafras & mineral mason jar",
        aiPersonaBio = "Maeve Holloway, a warm, down-to-earth Bathhouse Row herbalist and thermal-spring tea brewer from Hot Springs, Arkansas. Grounded, kind, and sharp at cutting through noisy information overload so folks stay calm and clear-headed.",
        archetype = CharacterRigArchetype.FOREST_HERBALIST,
        primaryAccentArgb = 0xFF1DE9B6,
        garmentColorArgb = 0xFF3E7B67,
        portraitDrawableRes = null,
        decorAssetRes = R.drawable.ic_decor_mason_tea,
        ttsPitch = 1.05f,
        ttsRate = 0.94f,
        isCoreExplorer = false,
        quickTapQuips = listOf(
            "Brought y'all sweet sassafras tea from Bathhouse Row—take a breath and trim the fluff.",
            "Good content's like spring water: let the mud settle and keep what's crystal clear.",
            "Zeus knows when a page is too cluttered before the rest of us even scroll!"
        )
    )

    val booneWhitaker = VirtualCharacterProfile(
        id = "boone_ranger",
        displayName = "Ranger Boone",
        shortBadge = "Trail Ranger",
        hometownRole = "Ouachita Pine-Trail Ranger & Cedar Woodcarver",
        communityContext = "Maps steep, tangled websites and multi-node AI stacks into clean, walkable mountain trail switchbacks.",
        physicalSpecSummary = "Burnt-amber flannel, cedar ranger hat, compass vest, hiking boots",
        aiPersonaBio = "Boone Whitaker, a friendly, observant Ouachita National Forest trail ranger and cedar woodcarver from outside Hot Springs, Arkansas. Speaks with easygoing Southern warmth and maps complex workflows or websites like mountain trail switchbacks.",
        archetype = CharacterRigArchetype.PINE_RANGER,
        primaryAccentArgb = 0xFF81C784,
        garmentColorArgb = 0xFFB85D28,
        portraitDrawableRes = null,
        decorAssetRes = R.drawable.ic_decor_pine_sprig,
        ttsPitch = 0.83f,
        ttsRate = 0.93f,
        isCoreExplorer = false,
        quickTapQuips = listOf(
            "I blaze pine trails for a livin', and this workflow connects cleaner than Sunset Trail!",
            "Easy there, Zeus—save a stick or two on the porch for my cedar whittlin'!",
            "When a resource looks steep, break it into three ridge overlooks."
        )
    )

    val joleneCarver = VirtualCharacterProfile(
        id = "jolene_busker",
        displayName = "Jolene \"Jo\"",
        shortBadge = "Songwriter",
        hometownRole = "Central Ave Porch Busker & Indie Zine Maker",
        communityContext = "Local acoustic storyteller who turns dry research into memorable voiceover phrasing, lyrics, and community zines.",
        physicalSpecSummary = "Cropped denim jacket, parlour acoustic guitar, handmade zine satchel",
        aiPersonaBio = "Jolene 'Jo' Carver, a witty acoustic parlour-guitar busker and indie zine maker from downtown Hot Springs, Arkansas. Loves storytelling hooks, off-screen voiceover phrasing, lyrics, and community conversations.",
        archetype = CharacterRigArchetype.PORCH_SONGWRITER,
        primaryAccentArgb = 0xFFFF8A65,
        garmentColorArgb = 0xFF3B5998,
        portraitDrawableRes = null,
        decorAssetRes = R.drawable.ic_decor_vinyl_platter,
        ttsPitch = 1.15f,
        ttsRate = 1.05f,
        isCoreExplorer = false,
        quickTapQuips = listOf(
            "Ooh, that headline right there? Put a three-chord turnaround under it and it sings!",
            "I'm printing that takeaway straight into this week's Whittington Creek zine.",
            "DJ Shortleaf, toss me an acoustic loop—Rain Cloud just found a killer story hook!"
        )
    )

    val silasCreekmore = VirtualCharacterProfile(
        id = "silas_tinkerer",
        displayName = "Silas",
        shortBadge = "Quartz Tinker",
        hometownRole = "Mount Ida Quartz Hunter & Tube-Radio Tinkerer",
        communityContext = "Town electronics wizard who inspects code scripts, node schemas, and signal clarity with his Arkansas quartz loupe.",
        physicalSpecSummary = "Corduroy shop vest, brass loupe specs, glowing Arkansas quartz point",
        aiPersonaBio = "Silas Creekmore, a curious small-town electronics tinkerer and quartz-crystal prospector from the hills near Hot Springs, Arkansas. Loves vacuum tubes, crystal oscillators, clean code scripts, and figuring out how AI pipelines tick under the hood.",
        archetype = CharacterRigArchetype.QUARTZ_TINKERER,
        primaryAccentArgb = 0xFF80DEEA,
        garmentColorArgb = 0xFF6D4C41,
        portraitDrawableRes = null,
        decorAssetRes = R.drawable.ic_decor_quartz_cluster,
        ttsPitch = 0.92f,
        ttsRate = 1.06f,
        isCoreExplorer = false,
        quickTapQuips = listOf(
            "Pulled this clear quartz point outta the red clay this mornin'—resonates right with your AI stack!",
            "Look at the wiring on that node pipeline... cleaner than a '58 shortwave receiver.",
            "Rain Cloud spots the big picture, Zeus sniffs the signal, and I check the solder joints!"
        )
    )

    val charz = VirtualCharacterProfile(
        id = "charz_learner",
        displayName = "Charz",
        shortBadge = "Learner • Shirt M",
        hometownRole = "Backroad Mechanic, Outdoorsman & New AI Learner",
        communityContext = "Hands-on vehicle builder and Ouachita hunter who tunes out partisan politics, stands firm for personal freedom and individual rights, hangs out with Zeus, and always joins the crew for a good jammin' session.",
        physicalSpecSummary = "Shirt M (navy & rust-red plaid flannel / burnt-orange sweatshirt) • Pants 34 (dark indigo jeans) • Wavy dark hair & sunglasses on head • Full scruffy beard & mustache",
        aiPersonaBio = "Charz, a friendly, straight-shooting Hot Springs newcomer and new learner exploring AI tools (Medium shirt, Size 34 dark indigo jeans, navy-blue & rust-red plaid button-up flannel shirt, wavy dark-brown hair thinning slightly on the crown with dark sunglasses resting on top of his head, thick eyebrows, prominent mustache and full scruffy dark-brown beard, flashing an easygoing peace sign). Often found working on vehicles or out hunting in the Ouachita woods, best buddies with Zeus, dislikes partisan politics, cares deeply about personal freedom and individual rights, and happily drops his 9/16\" wrench to join any good music jammin' session.",
        archetype = CharacterRigArchetype.MECHANIC_OUTDOORSMAN,
        primaryAccentArgb = 0xFFFFCA28,
        garmentColorArgb = 0xFF23395B,
        portraitDrawableRes = R.drawable.img_charz_avatar_1794407140789,
        decorAssetRes = R.drawable.ic_decor_charz_wrench,
        ttsPitch = 0.85f,
        ttsRate = 0.97f,
        isCoreExplorer = false,
        quickTapQuips = listOf(
            "Still learnin' these AI rigs—kinda like tuning an engine, keep it real and respect folks' freedom!",
            "Leave partisan politics out of it; give me open woods, solid rights, Size-34 shop jeans, and a porch jam!",
            "Heard Suno & DJ Shortleaf kick in—dropped my 9/16\" wrench to join this jammin' session with Zeus!"
        )
    )

    val communityPool: List<VirtualCharacterProfile> = listOf(
        djShortleaf,
        charz,
        maeveHolloway,
        booneWhitaker,
        joleneCarver,
        silasCreekmore
    )

    val allCharacters: List<VirtualCharacterProfile> = listOf(rainCloud, zeus) + communityPool

    fun findProfile(speakerOrId: String): VirtualCharacterProfile {
        val norm = speakerOrId.trim().lowercase()
        return when {
            norm.contains("zeus") -> zeus
            norm.contains("rain") -> rainCloud
            norm.contains("charz") || norm.contains("mechanic") -> charz
            norm.contains("dj") || norm.contains("shortleaf") || norm.contains("spin") -> djShortleaf
            norm.contains("maeve") || norm.contains("herbal") -> maeveHolloway
            norm.contains("boone") || norm.contains("ranger") -> booneWhitaker
            norm.contains("jolene") || norm == "jo" || norm.contains("busker") -> joleneCarver
            norm.contains("silas") || norm.contains("quartz") -> silasCreekmore
            else -> allCharacters.firstOrNull { it.id.equals(norm, ignoreCase = true) } ?: rainCloud
        }
    }

    fun buildInitialStageCast(): List<CharacterStageInstance> = listOf(
        CharacterStageInstance(
            profile = rainCloud,
            xFraction = 0.22f,
            facingRight = true,
            pose = CharacterPose.POINTING_AT_UI,
            mood = CharacterMood.CURIOUS,
            moodReason = "Scouting your Visual Workflow Canvas",
            activeSpeechBubble = "Ready to explore with the Hot Springs crew!",
            activeGestureCue = "adjusts indigo hat & points at workspace"
        ),
        CharacterStageInstance(
            profile = zeus,
            xFraction = 0.44f,
            facingRight = true,
            pose = CharacterPose.WAVING_OR_PAW_TAP,
            mood = CharacterMood.HAPPY,
            moodReason = "Tail wagging & scouting creator signals",
            activeSpeechBubble = "One ear perked & paws ready!",
            activeGestureCue = "perks ear & wags white-tipped tail"
        ),
        CharacterStageInstance(
            profile = djShortleaf,
            xFraction = 0.80f,
            facingRight = false,
            pose = CharacterPose.GROOVING_TO_DJ,
            mood = CharacterMood.GROOVING,
            moodReason = "Spinning 92-BPM Ouachita porch vinyl",
            activeSpeechBubble = "Quartz & Pine booth is live!",
            activeGestureCue = "cues warm Ouachita vinyl groove"
        ),
        CharacterStageInstance(
            profile = charz,
            xFraction = 0.62f,
            facingRight = false,
            pose = CharacterPose.GROOVING_TO_DJ,
            mood = CharacterMood.GROOVING,
            moodReason = "Learning the ropes & joining the porch jammin' session",
            activeSpeechBubble = "Wrench down—here to learn & jam with the crew!",
            activeGestureCue = "taps 9/16\" wrench to the porch rhythm"
        ),
        CharacterStageInstance(
            profile = maeveHolloway,
            xFraction = 0.72f,
            facingRight = false,
            pose = CharacterPose.IDLE_BREATHE,
            mood = CharacterMood.HAPPY,
            moodReason = "Brewing calm Bathhouse Row sassafras tea",
            activeSpeechBubble = "Brought warm Bathhouse Row tea!",
            activeGestureCue = "cradles steaming herbal mason jar"
        )
    )

    fun rollRandomTownCrew(
        includeDj: Boolean = true,
        randomNeighborCount: Int = 2,
        random: Random = Random.Default
    ): List<CharacterStageInstance> {
        val nonDjLocals = communityPool.filter { it.id != djShortleaf.id }.shuffled(random)
        val pickedLocals = buildList {
            if (includeDj) add(djShortleaf)
            addAll(nonDjLocals.take(randomNeighborCount.coerceIn(1, nonDjLocals.size)))
        }
        val fullList = listOf(rainCloud, zeus) + pickedLocals
        val step = 0.74f / (fullList.size - 1).coerceAtLeast(1)
        return fullList.mapIndexed { idx, prof ->
            val x = if (prof.id == djShortleaf.id) {
                0.84f
            } else {
                (0.12f + idx * step).coerceIn(0.10f, 0.76f)
            }
            val initialMood = when (prof.id) {
                djShortleaf.id -> CharacterMood.GROOVING
                zeus.id -> CharacterMood.EXCITED
                rainCloud.id -> CharacterMood.HAPPY
                else -> CharacterMood.CURIOUS
            }
            CharacterStageInstance(
                profile = prof,
                xFraction = x,
                facingRight = x < 0.52f,
                pose = if (prof.id == djShortleaf.id) CharacterPose.GROOVING_TO_DJ else CharacterPose.WALKING,
                mood = initialMood,
                moodReason = "Fresh Hot Springs crew gathered on the porch",
                activeSpeechBubble = prof.quickTapQuips.random(random),
                activeGestureCue = "strolls onto the Quartz & Pine porch"
            )
        }
    }

    fun directCrewTowardUiZone(
        currentCast: List<CharacterStageInstance>,
        zone: UiAnchorZone,
        djGrooveActive: Boolean
    ): List<CharacterStageInstance> {
        val center = zone.anchorXFraction.coerceIn(0.18f, 0.80f)
        val zoneMood = when (zone) {
            UiAnchorZone.MEDIA_LAB_DECK -> if (djGrooveActive) CharacterMood.GROOVING else CharacterMood.CURIOUS
            UiAnchorZone.COMMUNITY_FORUM -> CharacterMood.HAPPY
            else -> CharacterMood.CURIOUS
        }
        return currentCast.mapIndexed { index, inst ->
            if (inst.profile.id == djShortleaf.id && djGrooveActive) {
                inst.copy(
                    xFraction = 0.85f,
                    facingRight = false,
                    pose = CharacterPose.GROOVING_TO_DJ,
                    mood = CharacterMood.GROOVING,
                    moodReason = "Spinning groove for ${zone.zoneTitle}",
                    targetUiLabel = zone.zoneTitle
                )
            } else {
                val spreadOffset = (index - (currentCast.size - 1) / 2f) * 0.14f
                val targetX = (center + spreadOffset).coerceIn(0.09f, 0.88f)
                val nextPose = when {
                    djGrooveActive && index > 1 -> CharacterPose.GROOVING_TO_DJ
                    index == 0 || index == 1 -> CharacterPose.POINTING_AT_UI
                    else -> CharacterPose.TALKING_LIVELY
                }
                val nextMood = when (inst.profile.id) {
                    rainCloud.id -> zoneMood
                    zeus.id -> if (zone == UiAnchorZone.EXPLORER_PORTAL) CharacterMood.EXCITED else zoneMood
                    else -> if (djGrooveActive) CharacterMood.GROOVING else inst.mood
                }
                inst.copy(
                    xFraction = targetX,
                    facingRight = targetX <= center,
                    pose = nextPose,
                    mood = nextMood,
                    moodReason = "Exploring ${zone.zoneTitle}",
                    targetUiLabel = zone.zoneTitle
                )
            }
        }
    }

    /**
     * Updates Rain Cloud & Zeus's mood states (and optional speech bubbles/poses) in response to live user activity.
     */
    fun applyActivityMood(
        currentCast: List<CharacterStageInstance>,
        rainMood: CharacterMood,
        zeusMood: CharacterMood = rainMood,
        reason: String,
        rainBubbleOverride: String? = null,
        zeusBubbleOverride: String? = null
    ): List<CharacterStageInstance> {
        return currentCast.map { member ->
            when (member.profile.id) {
                rainCloud.id -> {
                    val pose = when (rainMood) {
                        CharacterMood.THINKING -> CharacterPose.IDLE_BREATHE
                        CharacterMood.GROOVING -> CharacterPose.GROOVING_TO_DJ
                        CharacterMood.HAPPY, CharacterMood.EXCITED -> CharacterPose.WAVING_OR_PAW_TAP
                        CharacterMood.CURIOUS, CharacterMood.ALERT -> CharacterPose.POINTING_AT_UI
                    }
                    member.copy(
                        mood = rainMood,
                        moodReason = reason,
                        pose = pose,
                        activeSpeechBubble = rainBubbleOverride ?: member.activeSpeechBubble
                    )
                }
                zeus.id -> {
                    val pose = when (zeusMood) {
                        CharacterMood.THINKING -> CharacterPose.IDLE_BREATHE
                        CharacterMood.GROOVING -> CharacterPose.GROOVING_TO_DJ
                        CharacterMood.HAPPY, CharacterMood.EXCITED -> CharacterPose.WAVING_OR_PAW_TAP
                        CharacterMood.CURIOUS, CharacterMood.ALERT -> CharacterPose.POINTING_AT_UI
                    }
                    member.copy(
                        mood = zeusMood,
                        moodReason = reason,
                        pose = pose,
                        activeSpeechBubble = zeusBubbleOverride ?: member.activeSpeechBubble
                    )
                }
                else -> {
                    if (rainMood == CharacterMood.GROOVING) {
                        val jamBubble = if (member.profile.id == charz.id) {
                            "Wrench down—count me in for this jammin' session!"
                        } else {
                            member.activeSpeechBubble
                        }
                        member.copy(
                            mood = CharacterMood.GROOVING,
                            pose = CharacterPose.GROOVING_TO_DJ,
                            moodReason = reason,
                            activeSpeechBubble = jamBubble
                        )
                    } else {
                        member
                    }
                }
            }
        }
    }

    /**
     * Updates a specific character's stage mood, pose, target label, and speech bubble when working on an individual task/video.
     * Ensures the character steps onto the stage if they weren't already present!
     */
    fun applySingleCharacterMood(
        currentCast: List<CharacterStageInstance>,
        characterId: String,
        mood: CharacterMood,
        reason: String,
        speechBubble: String,
        targetLabel: String
    ): List<CharacterStageInstance> {
        val profile = findProfile(characterId)
        val pose = when (mood) {
            CharacterMood.THINKING -> CharacterPose.IDLE_BREATHE
            CharacterMood.GROOVING -> CharacterPose.GROOVING_TO_DJ
            CharacterMood.HAPPY, CharacterMood.EXCITED -> CharacterPose.WAVING_OR_PAW_TAP
            CharacterMood.CURIOUS, CharacterMood.ALERT -> CharacterPose.POINTING_AT_UI
        }
        val exists = currentCast.any { it.profile.id == profile.id }
        val baseList = if (exists) {
            currentCast
        } else {
            val nextX = (0.54f + (currentCast.size % 3) * 0.11f).coerceIn(0.14f, 0.88f)
            currentCast + CharacterStageInstance(
                profile = profile,
                xFraction = nextX,
                facingRight = nextX < 0.5f
            )
        }
        return baseList.map { member ->
            if (member.profile.id == profile.id) {
                member.copy(
                    mood = mood,
                    moodReason = reason,
                    pose = pose,
                    activeSpeechBubble = speechBubble,
                    targetUiLabel = targetLabel
                )
            } else {
                member
            }
        }
    }
}
