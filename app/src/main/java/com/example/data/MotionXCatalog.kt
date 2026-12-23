package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.model.*

object MotionXCatalog {

    val storyTopics = listOf(
        "The Village School Dream",
        "The Honest Ledger",
        "Life by the Riverbank",
        "A Mother's Quiet Sacrifice",
        "Two Friends and One Coin",
        "Victory of Honesty",
        "Small Shop Big Success",
        "The Lost Kite",
        "A Rainy Evening Lesson",
        "The Midnight Footsteps",
        "Science Fair Spark",
        "Kindness Returned"
    )

    val motionTopics = listOf(
        "Why Views Stop Growing",
        "5 Habits That Build Focus",
        "Smart Money Rules",
        "Learn English Faster",
        "Start a Small Business",
        "Morning Routine Blueprint",
        "Study Smarter Not Longer",
        "Avoid These Creator Mistakes"
    )

    val characters: List<CharacterRig> = listOf(
        CharacterRig("rafi", "Rafi", "Lead Hero", false, false, false, OutfitKind.SHIRT, Color(0xFFD69A70), Color(0xFF1D1B28), Color(0xFF2563EB), Color(0xFF1E293B)),
        CharacterRig("mina", "Mina", "Smart Lead", true, false, false, OutfitKind.DRESS, Color(0xFFDFAA82), Color(0xFF1B1924), Color(0xFFE11D48), Color(0xFF881337)),
        CharacterRig("sumon", "Sumon", "Best Friend", false, false, false, OutfitKind.HOODIE, Color(0xFFC98B62), Color(0xFF27222E), Color(0xFF059669), Color(0xFF0F172A)),
        CharacterRig("mother", "Mom", "Caring Mother", true, false, false, OutfitKind.DRESS, Color(0xFFD8A07A), Color(0xFF2B2735), Color(0xFF7C3AED), Color(0xFF4C1D95)),
        CharacterRig("father", "Dad", "Hardworking Father", false, false, false, OutfitKind.TUNIC, Color(0xFFC5875E), Color(0xFF33303E), Color(0xFF0284C7), Color(0xFF1E293B)),
        CharacterRig("grandma", "Grandma", "Wise Elder", true, true, false, OutfitKind.DRESS, Color(0xFFD8A280), Color(0xFFD1D5DB), Color(0xFFD97706), Color(0xFF78350F), hasGlasses = true),
        CharacterRig("grandpa", "Grandpa", "Village Elder", false, true, false, OutfitKind.TUNIC, Color(0xFFC78D68), Color(0xFFE5E7EB), Color(0xFFF3F4F6), Color(0xFF475569), hasGlasses = true, hasCap = true),
        CharacterRig("teacher", "Mr. Rahman", "Teacher", false, false, false, OutfitKind.SUIT, Color(0xFFD2966E), Color(0xFF1F2937), Color(0xFF334155), Color(0xFF0F172A), hasGlasses = true),
        CharacterRig("teacherf", "Ms. Clara", "Educator", true, false, false, OutfitKind.DRESS, Color(0xFFE3B18E), Color(0xFF3B241A), Color(0xFF0D9488), Color(0xFF134E4A), hasGlasses = true),
        CharacterRig("doctor", "Dr. Karim", "Physician", false, false, false, OutfitKind.COAT, Color(0xFFD99E76), Color(0xFF1F2937), Color(0xFFF8FAFC), Color(0xFF1E293B), hasGlasses = true),
        CharacterRig("nurse", "Nurse Maya", "Healthcare", true, false, false, OutfitKind.COAT, Color(0xFFE2AE89), Color(0xFF261D19), Color(0xFF38BDF8), Color(0xFF0369A1)),
        CharacterRig("shopkeeper", "Tariq", "Shopkeeper", false, false, false, OutfitKind.APRONS, Color(0xFFC78860), Color(0xFF1C1917), Color(0xFFF59E0B), Color(0xFF292524)),
        CharacterRig("farmer", "Hamid", "Farmer", false, false, false, OutfitKind.TUNIC, Color(0xFFB97B52), Color(0xFF27272A), Color(0xFF65A30D), Color(0xFF3F6212), hasCap = true),
        CharacterRig("student_boy", "Leo", "Student", false, false, true, OutfitKind.UNIFORM, Color(0xFFDFA77E), Color(0xFF1F1D2B), Color(0xFFFFFFFF), Color(0xFF1D4ED8)),
        CharacterRig("student_girl", "Nadia", "Student", true, false, true, OutfitKind.UNIFORM, Color(0xFFE5B38D), Color(0xFF261D19), Color(0xFFFFFFFF), Color(0xFF1E40AF)),
        CharacterRig("officer", "Inspector Roy", "Officer", false, false, false, OutfitKind.SUIT, Color(0xFFC98B63), Color(0xFF18181B), Color(0xFF92400E), Color(0xFF451A03), hasCap = true),
        CharacterRig("scientist", "Dr. Nova", "Scientist", true, false, false, OutfitKind.COAT, Color(0xFFE0AC86), Color(0xFF312E81), Color(0xFFF1F5F9), Color(0xFF334155), hasGlasses = true),
        CharacterRig("delivery", "Sam", "Courier", false, false, false, OutfitKind.JACKET, Color(0xFFD1946B), Color(0xFF1E1B4B), Color(0xFFEA580C), Color(0xFF1E293B), hasCap = true),
        CharacterRig("chef", "Chef Omar", "Cook", false, false, false, OutfitKind.APRONS, Color(0xFFD4966D), Color(0xFF1C1917), Color(0xFFFFFFFF), Color(0xFF374151), hasCap = true),
        CharacterRig("kid_boy", "Toby", "Young Boy", false, false, true, OutfitKind.SHIRT, Color(0xFFE6B590), Color(0xFF3B241A), Color(0xFFEF4444), Color(0xFF1E3A8A)),
        CharacterRig("kid_girl", "Lily", "Young Girl", true, false, true, OutfitKind.DRESS, Color(0xFFEBC09E), Color(0xFF4A2E20), Color(0xFFEC4899), Color(0xFF831843)),
        CharacterRig("judge", "Justice Vance", "Magistrate", false, true, false, OutfitKind.SUIT, Color(0xFFCE926B), Color(0xFFD1D5DB), Color(0xFF111827), Color(0xFF1F2937), hasGlasses = true),
        CharacterRig("reporter", "Aria", "Journalist", true, false, false, OutfitKind.JACKET, Color(0xFFE1AE88), Color(0xFF2E1E17), Color(0xFF6366F1), Color(0xFF1E1B4B)),
        CharacterRig("worker", "Babu", "Builder", false, false, false, OutfitKind.SHIRT, Color(0xFFBE7F56), Color(0xFF1F2937), Color(0xFFFACC15), Color(0xFF334155), hasCap = true)
    )

    val backgrounds: List<BackgroundSpec> = listOf(
        BackgroundSpec("courtyard", "Sunny Courtyard", "Village", Color(0xFF60A5FA), Color(0xFFBAE6FD), Color(0xFFD9B382), Color(0xFF16A34A)),
        BackgroundSpec("village", "Green Village", "Village", Color(0xFF38BDF8), Color(0xFFE0F2FE), Color(0xFF4ADE80), Color(0xFF15803D)),
        BackgroundSpec("river", "Riverbank", "Nature", Color(0xFF0EA5E9), Color(0xFFBAE6FD), Color(0xFF0284C7), Color(0xFF22C55E)),
        BackgroundSpec("market", "Town Market", "Town", Color(0xFF7DD3FC), Color(0xFFFEF3C7), Color(0xFFA8A29E), Color(0xFFEA580C)),
        BackgroundSpec("tea_stall", "Corner Tea Stall", "Town", Color(0xFFF59E0B), Color(0xFFFDE68A), Color(0xFF78716C), Color(0xFFB45309)),
        BackgroundSpec("school", "School Campus", "Education", Color(0xFF60A5FA), Color(0xFFDBEAFE), Color(0xFF22C55E), Color(0xFFDC2626)),
        BackgroundSpec("classroom", "Classroom", "Education", Color(0xFFFEF9C3), Color(0xFFFEF08A), Color(0xFFCA8A04), Color(0xFF166534), isIndoor = true),
        BackgroundSpec("home", "Cozy Home", "Indoor", Color(0xFFFDE68A), Color(0xFFFEF3C7), Color(0xFFB45309), Color(0xFF0F766E), isIndoor = true),
        BackgroundSpec("living_room", "Living Room", "Indoor", Color(0xFFE0E7FF), Color(0xFFC7D2FE), Color(0xFF92400E), Color(0xFF4F46E5), isIndoor = true),
        BackgroundSpec("bedroom", "Bedroom", "Indoor", Color(0xFF312E81), Color(0xFF1E1B4B), Color(0xFF475569), Color(0xFF818CF8), isIndoor = true, isNight = true),
        BackgroundSpec("kitchen", "Warm Kitchen", "Indoor", Color(0xFFFFEDD5), Color(0xFFFED7AA), Color(0xFF9A3412), Color(0xFFEA580C), isIndoor = true),
        BackgroundSpec("hospital", "City Clinic", "Indoor", Color(0xFFE0F2FE), Color(0xFFBAE6FD), Color(0xFFCBD5E1), Color(0xFF0284C7), isIndoor = true),
        BackgroundSpec("office", "Modern Office", "City", Color(0xFFCBD5E1), Color(0xFFE2E8F0), Color(0xFF475569), Color(0xFF2563EB), isIndoor = true),
        BackgroundSpec("city_street", "City Street", "City", Color(0xFF3B82F6), Color(0xFF93C5FD), Color(0xFF334155), Color(0xFFF59E0B)),
        BackgroundSpec("forest", "Deep Forest", "Nature", Color(0xFF065F46), Color(0xFF34D399), Color(0xFF14532D), Color(0xFF65A30D)),
        BackgroundSpec("field", "Golden Wheat Field", "Nature", Color(0xFF38BDF8), Color(0xFFFDE047), Color(0xFFEAB308), Color(0xFF84CC16)),
        BackgroundSpec("night_road", "Moonlit Road", "Night", Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF1E293B), Color(0xFFFACC15), isNight = true),
        BackgroundSpec("veranda", "Front Porch", "Indoor", Color(0xFFFDBA74), Color(0xFFFED7AA), Color(0xFF92400E), Color(0xFF15803D), isIndoor = true),
        BackgroundSpec("shop", "General Store", "Town", Color(0xFFFEF3C7), Color(0xFFFDE68A), Color(0xFF78350F), Color(0xFF059669), isIndoor = true),
        BackgroundSpec("farm", "Dairy Farm", "Village", Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFF22C55E), Color(0xFFB45309)),
        BackgroundSpec("library", "Quiet Library", "Education", Color(0xFFFEF3C7), Color(0xFFFDE68A), Color(0xFF78350F), Color(0xFF92400E), isIndoor = true),
        BackgroundSpec("bridge", "Stone Bridge", "Nature", Color(0xFFFB923C), Color(0xFFFDE68A), Color(0xFF0369A1), Color(0xFF64748B)),
        BackgroundSpec("station", "Train Station", "City", Color(0xFF64748B), Color(0xFFCBD5E1), Color(0xFF334155), Color(0xFFEF4444)),
        BackgroundSpec("lab", "Science Lab", "Education", Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF334155), Color(0xFF38BDF8), isIndoor = true)
    )

    val propNames = listOf(
        "Ledger Book", "Money Jar", "Backpack", "Umbrella", "Lantern",
        "Smartphone", "Tea Cup", "School Globe", "Briefcase", "Trophy",
        "Clock", "Gift Box", "Laptop", "Letter", "Microscope", "Plant Pot"
    )

    val animalNames = listOf(
        "Chicken", "Goat", "Cow", "Cat", "Dog", "Sparrow", "Pigeon", "Horse"
    )

    val vehicleNames = listOf(
        "Bicycle", "Rickshaw", "Boat", "Car", "Bus", "Ambulance"
    )

    val defaultTextMotionScript: String = """
        [Growth Secret] Videos uploaded, zero views? | zero views
        ! Posting random clips | Low reach
        + Smart structure | Strong hook
        list: 3 Winning Steps | Clear hook, Emotion voiceover, Crisp captions
        toggle: Audio Quality / Slower Storytelling Wins
        CTA: Save & Share Today | MOTIONX
    """.trimIndent()

    fun sampleScriptForTheme(theme: TextMotionTheme): String = when (theme) {
        TextMotionTheme.MAROON -> defaultTextMotionScript
        TextMotionTheme.BLACK_YELLOW -> """
            yhook: Turn Any Story Into Animated Video | Animated Video
            stats: Everything Inside One Studio | One Studio | 24 Characters, 24 Scenes, MP4 Export
            question: How Fast Can You Create? | How Fast
            steps: Create in 3 Simple Steps | Write or Paste JSON, Add Slower Emotion Voice, Export Full HD MP4
            CTA: Start Creating Now | STUDIO
        """.trimIndent()
        TextMotionTheme.BLUE_SCIENCE -> """
            question: Why Does Active Recall Beat Cramming? | Active Recall
            book: The Smart Study Blueprint | 2x Retention
            bars: Learning Efficiency | Passive Reading 25, Practice Tests 80, Teaching Others 95
            grid: Core Pillars | Spaced Repetition, Deep Focus, Rest & Sleep
            CTA: Apply This Today | LEARN
        """.trimIndent()
        TextMotionTheme.YELLOW_KARAOKE -> """
            [Morning Mindset] Own the first hour of sunrise | first hour
            list: Morning Rituals | Hydrate first, Plan three goals, Move for 20 minutes
            toggle: Endless Scrolling / Intentional Action
            CTA: Build Your Streak | FOCUS
        """.trimIndent()
        TextMotionTheme.NEON_RETRO -> """
            [Creator Signal] Stand out in a noisy feed | noisy feed
            ! Blending in with generic text | Ignored
            + Kinetic rhythm and contrast | Unforgettable
            CTA: Launch Your Story | NEON
        """.trimIndent()
        TextMotionTheme.GOLD_STICK -> """
            stick: Confidence needs deep roots first | deep roots
            question: Ego or Quiet Preparation? | Preparation
            stick: Build the bridge before crossing | the bridge
            CTA: Grow Every Day | GOLD
        """.trimIndent()
        TextMotionTheme.GREEN_TUTORIAL -> """
            [Step-by-Step] Master JSON Video Creation | JSON Video
            steps: Studio Workflow | Copy Prompt Form, Paste Valid JSON, Preview & Export MP4
            + Zero lag native rendering | Fast MP4
            CTA: Try JSON Studio | BUILD
        """.trimIndent()
        TextMotionTheme.RED_BLACK -> """
            [Mistake Alert] 3 Things Killing Audience Retention | Killing Audience
            ! Slow boring intro | Instant swipe
            ! No clear subtitle pacing | Lost focus
            + Emotion-paced voiceover | Full watch time
            CTA: Fix Your Next Video | WIN
        """.trimIndent()
    }

    val stockTemplates: List<StockStoryTemplate> = listOf(
        StockStoryTemplate(
            id = "village_school",
            title = "The Village School Dream",
            genre = StoryGenre.LIFE,
            aspectRatio = AspectRatio.RATIO_9_16,
            mode = VideoMode.CARTOON_2D,
            summary = "Rafi and Ms. Clara fight to keep the riverside classroom open for every child.",
            scenes = listOf(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = "The Village School Dream",
                    voiceText = "The Village School Dream.",
                    emotion = CharacterEmotion.NORMAL,
                    bgId = "school",
                    durationSec = 2.6f,
                    cameraShot = CameraShot.WIDE,
                    cameraMove = CameraMove.ZOOM_IN
                ),
                CartoonScene(
                    speaker = "Narrator",
                    text = "Every morning before sunrise, students gathered beneath the old banyan tree.",
                    voiceText = "Every morning before sunrise, students gathered beneath the old banyan tree.",
                    emotion = CharacterEmotion.NORMAL,
                    bgId = "village",
                    durationSec = 5.0f,
                    cameraShot = CameraShot.ESTABLISH,
                    cameraMove = CameraMove.PAN,
                    actors = listOf(
                        ActorSpec("student_boy", "Leo", 0.35f, action = CharacterAction.WALK),
                        ActorSpec("student_girl", "Nadia", 0.65f, action = CharacterAction.WALK)
                    ),
                    animals = listOf("Sparrow")
                ),
                CartoonScene(
                    speaker = "Ms. Clara",
                    text = "Even without a roof, our curiosity will build the brightest future.",
                    voiceText = "Even without a roof... our curiosity will build the brightest future.",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "school",
                    durationSec = 5.2f,
                    cameraShot = CameraShot.MEDIUM,
                    cameraMove = CameraMove.ZOOM_IN,
                    actors = listOf(
                        ActorSpec("teacherf", "Ms. Clara", 0.35f, action = CharacterAction.TALK, emotion = CharacterEmotion.EMOTIONAL),
                        ActorSpec("rafi", "Rafi", 0.68f, action = CharacterAction.IDLE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Rafi",
                    text = "Look! The villagers brought bricks, timber, and lanterns to finish our classroom!",
                    voiceText = "Look! The villagers brought bricks, timber, and lanterns to finish our classroom!",
                    emotion = CharacterEmotion.EXCITED,
                    bgId = "courtyard",
                    durationSec = 5.0f,
                    cameraShot = CameraShot.WIDE,
                    cameraMove = CameraMove.TRACKING,
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.25f, action = CharacterAction.POINT, emotion = CharacterEmotion.EXCITED),
                        ActorSpec("worker", "Babu", 0.55f, action = CharacterAction.CARRY),
                        ActorSpec("farmer", "Hamid", 0.80f, action = CharacterAction.WAVE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Narrator",
                    text = "When a whole community unites, no dream is ever too small.",
                    voiceText = "When a whole community unites... no dream is ever too small.",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "classroom",
                    durationSec = 4.8f,
                    cameraShot = CameraShot.WIDE,
                    cameraMove = CameraMove.ZOOM_OUT,
                    actors = listOf(
                        ActorSpec("teacherf", "Ms. Clara", 0.35f, action = CharacterAction.WAVE, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("student_boy", "Leo", 0.58f, action = CharacterAction.LAUGH, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("student_girl", "Nadia", 0.78f, action = CharacterAction.LAUGH, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    )
                )
            )
        ),
        StockStoryTemplate(
            id = "honest_ledger",
            title = "The Honest Ledger",
            genre = StoryGenre.FINANCE,
            aspectRatio = AspectRatio.RATIO_16_9,
            mode = VideoMode.CARTOON_2D,
            summary = "Two shopkeepers learn why transparent accounting beats quick shortcuts.",
            scenes = listOf(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = "The Honest Ledger",
                    voiceText = "The Honest Ledger.",
                    bgId = "shop",
                    durationSec = 2.6f
                ),
                CartoonScene(
                    speaker = "Tariq",
                    text = "Five thousand saved this month, Mina. Every penny is written clearly in our book.",
                    voiceText = "Five thousand saved this month, Mina. Every penny is written clearly in our book.",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "shop",
                    durationSec = 5.4f,
                    cameraShot = CameraShot.MEDIUM,
                    actors = listOf(
                        ActorSpec("shopkeeper", "Tariq", 0.36f, action = CharacterAction.WRITE, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("mina", "Mina", 0.66f, action = CharacterAction.IDLE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    motionGraphic = MotionGraphicCard(
                        headline = "Monthly Balance",
                        moneyBadge = "$5,000 Saved",
                        panelTitle = "Shop Ledger",
                        rows = listOf(
                            Triple("+", "Revenue", "$8,400"),
                            Triple("-", "Expenses", "$3,400"),
                            Triple("=", "Net Profit", "$5,000")
                        )
                    )
                ),
                CartoonScene(
                    speaker = "Mina",
                    text = "When customers trust your numbers, your small stall grows into a trusted store.",
                    voiceText = "When customers trust your numbers... your small stall grows into a trusted store.",
                    emotion = CharacterEmotion.NORMAL,
                    bgId = "market",
                    durationSec = 5.2f,
                    cameraShot = CameraShot.WIDE,
                    actors = listOf(
                        ActorSpec("mina", "Mina", 0.35f, action = CharacterAction.TALK, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("shopkeeper", "Tariq", 0.68f, action = CharacterAction.WAVE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    vehicles = listOf("Bicycle")
                )
            )
        ),
        StockStoryTemplate(
            id = "mothers_prayer",
            title = "A Mother's Quiet Sacrifice",
            genre = StoryGenre.LIFE,
            aspectRatio = AspectRatio.RATIO_9_16,
            mode = VideoMode.CARTOON_2D,
            summary = "An emotional story about unspoken care, patience, and coming back home.",
            scenes = listOf(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = "A Mother's Quiet Sacrifice",
                    voiceText = "A Mother's Quiet Sacrifice.",
                    bgId = "veranda",
                    durationSec = 2.8f,
                    timeOfDay = TimeOfDay.SUNSET
                ),
                CartoonScene(
                    speaker = "Mom",
                    text = "Take this warm coat, Rafi. The night wind gets sharp near the station.",
                    voiceText = "Take this warm coat, Rafi... The night wind gets sharp near the station.",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "veranda",
                    durationSec = 5.6f,
                    cameraShot = CameraShot.MEDIUM,
                    timeOfDay = TimeOfDay.SUNSET,
                    actors = listOf(
                        ActorSpec("mother", "Mom", 0.36f, action = CharacterAction.CARRY, emotion = CharacterEmotion.EMOTIONAL),
                        ActorSpec("rafi", "Rafi", 0.66f, action = CharacterAction.IDLE, emotion = CharacterEmotion.SAD, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Narrator",
                    text = "Months later, Rafi opened his old suitcase and found her folded savings tucked inside.",
                    voiceText = "Months later... Rafi opened his old suitcase... and found her folded savings tucked inside.",
                    emotion = CharacterEmotion.SAD,
                    bgId = "bedroom",
                    durationSec = 5.8f,
                    cameraShot = CameraShot.CLOSEUP,
                    cameraEffect = CameraEffect.SEPIA,
                    timeOfDay = TimeOfDay.NIGHT,
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.50f, action = CharacterAction.CRY, emotion = CharacterEmotion.SAD)
                    )
                ),
                CartoonScene(
                    speaker = "Rafi",
                    text = "I'm home, Mom. Every step I took was carried by your prayers.",
                    voiceText = "I'm home, Mom... Every step I took was carried by your prayers.",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "courtyard",
                    durationSec = 5.4f,
                    cameraShot = CameraShot.WIDE,
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.35f, action = CharacterAction.BEG, emotion = CharacterEmotion.EMOTIONAL),
                        ActorSpec("mother", "Mom", 0.66f, action = CharacterAction.PRAY, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    )
                )
            )
        ),
        StockStoryTemplate(
            id = "midnight_footsteps",
            title = "The Midnight Footsteps",
            genre = StoryGenre.HORROR,
            aspectRatio = AspectRatio.RATIO_9_16,
            mode = VideoMode.CARTOON_2D,
            summary = "Strange footsteps echo along the misty lane—until courage reveals the truth.",
            scenes = listOf(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = "The Midnight Footsteps",
                    voiceText = "The Midnight Footsteps.",
                    bgId = "night_road",
                    durationSec = 2.6f,
                    timeOfDay = TimeOfDay.NIGHT
                ),
                CartoonScene(
                    speaker = "Sumon",
                    text = "Did you hear that? Something is walking behind the bamboo grove...",
                    voiceText = "Did you hear that?... Something is walking behind the bamboo grove...",
                    emotion = CharacterEmotion.FEAR,
                    bgId = "night_road",
                    durationSec = 5.2f,
                    cameraShot = CameraShot.MEDIUM,
                    timeOfDay = TimeOfDay.NIGHT,
                    cameraEffect = CameraEffect.VIGNETTE,
                    actors = listOf(
                        ActorSpec("sumon", "Sumon", 0.42f, action = CharacterAction.THINK, emotion = CharacterEmotion.FEAR),
                        ActorSpec("rafi", "Rafi", 0.68f, action = CharacterAction.IDLE, emotion = CharacterEmotion.WORRIED, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Rafi",
                    text = "Hold the lantern steady! It's just Grandpa's lost calf looking for shelter!",
                    voiceText = "Hold the lantern steady! It's just Grandpa's lost calf looking for shelter!",
                    emotion = CharacterEmotion.SURPRISE,
                    bgId = "forest",
                    durationSec = 5.0f,
                    cameraShot = CameraShot.WIDE,
                    timeOfDay = TimeOfDay.NIGHT,
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.35f, action = CharacterAction.POINT, emotion = CharacterEmotion.SURPRISE),
                        ActorSpec("sumon", "Sumon", 0.66f, action = CharacterAction.LAUGH, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    animals = listOf("Cow")
                )
            )
        ),
        StockStoryTemplate(
            id = "comedy_cockroach",
            title = "The Brave Hero vs One Tiny Bug",
            genre = StoryGenre.COMEDY,
            aspectRatio = AspectRatio.RATIO_9_16,
            mode = VideoMode.CARTOON_2D,
            summary = "Sumon boasts about his bravery until a tiny kitchen visitor steals the spotlight.",
            scenes = listOf(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = "The Brave Hero",
                    voiceText = "The Brave Hero.",
                    bgId = "living_room",
                    durationSec = 2.4f
                ),
                CartoonScene(
                    speaker = "Sumon",
                    text = "Nothing in this whole neighborhood can scare me, Mina!",
                    voiceText = "Nothing in this whole neighborhood can scare me, Mina!",
                    emotion = CharacterEmotion.EXCITED,
                    bgId = "living_room",
                    durationSec = 4.4f,
                    actors = listOf(
                        ActorSpec("sumon", "Sumon", 0.36f, action = CharacterAction.POINT, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("mina", "Mina", 0.68f, action = CharacterAction.IDLE, emotion = CharacterEmotion.NORMAL, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Mina",
                    text = "Oh really? Look right next to your shoe—a flying beetle!",
                    voiceText = "Oh really? Look right next to your shoe—a flying beetle!",
                    emotion = CharacterEmotion.SURPRISE,
                    bgId = "kitchen",
                    durationSec = 4.4f,
                    actors = listOf(
                        ActorSpec("mina", "Mina", 0.35f, action = CharacterAction.POINT, emotion = CharacterEmotion.SURPRISE),
                        ActorSpec("sumon", "Sumon", 0.68f, action = CharacterAction.RUN, emotion = CharacterEmotion.FEAR, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Mina",
                    text = "Ha ha! So much for our fearless champion!",
                    voiceText = "Ha ha! So much for our fearless champion!",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "kitchen",
                    durationSec = 4.2f,
                    actors = listOf(
                        ActorSpec("mina", "Mina", 0.38f, action = CharacterAction.LAUGH, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("sumon", "Sumon", 0.68f, action = CharacterAction.CRY, emotion = CharacterEmotion.SAD, facingLeft = true)
                    )
                )
            )
        ),
        StockStoryTemplate(
            id = "dairy_farm_growth",
            title = "One Cow to Thriving Farm",
            genre = StoryGenre.FINANCE,
            aspectRatio = AspectRatio.RATIO_16_9,
            mode = VideoMode.CARTOON_2D,
            summary = "How patience, daily care, and reinvesting profits turned one cow into a thriving dairy farm.",
            scenes = listOf(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = "One Cow to Thriving Farm",
                    voiceText = "One Cow to Thriving Farm.",
                    bgId = "farm",
                    durationSec = 2.6f
                ),
                CartoonScene(
                    speaker = "Hamid",
                    text = "We started with just one cow and a simple wooden shed in the meadow.",
                    voiceText = "We started with just one cow and a simple wooden shed in the meadow.",
                    emotion = CharacterEmotion.NORMAL,
                    bgId = "farm",
                    durationSec = 4.8f,
                    actors = listOf(ActorSpec("farmer", "Hamid", 0.38f, action = CharacterAction.WORK)),
                    animals = listOf("Cow")
                ),
                CartoonScene(
                    speaker = "Narrator",
                    text = "By saving sixty percent of daily milk earnings, the herd doubled every season.",
                    voiceText = "By saving sixty percent of daily milk earnings, the herd doubled every season.",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "farm",
                    durationSec = 5.0f,
                    actors = listOf(
                        ActorSpec("farmer", "Hamid", 0.35f, action = CharacterAction.TALK, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("mother", "Mom", 0.66f, action = CharacterAction.CARRY, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    motionGraphic = MotionGraphicCard(
                        headline = "Farm Growth",
                        panelTitle = "Annual Progress",
                        chartValues = listOf("Yr 1" to 0.25f, "Yr 2" to 0.52f, "Yr 3" to 0.88f)
                    )
                )
            )
        ),
        StockStoryTemplate(
            id = "kinetic_maroon_promo",
            title = "Why Views Stop Growing",
            genre = StoryGenre.EDUCATION,
            aspectRatio = AspectRatio.RATIO_16_9,
            mode = VideoMode.TEXT_MOTION,
            summary = "Crimson Punch kinetic typography template for high-retention creator hooks.",
            motionTheme = TextMotionTheme.MAROON,
            motionScenes = listOf(
                TextMotionScene(type = TextMotionBlockType.HOOK, label = "Creator Hook", title = "Videos uploaded, zero views?", highlight = "zero views", subtitle = "Videos uploaded, zero views?", emotion = CharacterEmotion.SURPRISE, durationSec = 3.6f),
                TextMotionScene(type = TextMotionBlockType.PROBLEM, title = "Uploading without a clear hook", subtitle = "Uploading without a clear hook makes viewers scroll away.", emotion = CharacterEmotion.WORRIED, durationSec = 3.8f),
                TextMotionScene(type = TextMotionBlockType.SOLUTION, title = "Lead with emotion & crisp visuals", subtitle = "Lead with emotion and crisp visuals in the very first frame.", emotion = CharacterEmotion.HAPPY, durationSec = 3.8f),
                TextMotionScene(type = TextMotionBlockType.LIST, title = "3 Proven Pillars", items = listOf("Bold opening question", "Slower emotional voiceover", "Readable timed captions"), subtitle = "Focus on a bold opening question, slower emotional voiceover, and readable captions.", emotion = CharacterEmotion.NORMAL, durationSec = 4.2f),
                TextMotionScene(type = TextMotionBlockType.CTA, title = "Create Your Next Hit", highlight = "MOTIONX", subtitle = "Try MotionX Studio and bring your story to life.", emotion = CharacterEmotion.EXCITED, durationSec = 3.6f)
            )
        ),
        StockStoryTemplate(
            id = "kinetic_gold_stick",
            title = "Roots Before Height",
            genre = StoryGenre.LIFE,
            aspectRatio = AspectRatio.RATIO_9_16,
            mode = VideoMode.TEXT_MOTION,
            summary = "Golden Stick figure motivational video about quiet patience and steady growth.",
            motionTheme = TextMotionTheme.GOLD_STICK,
            motionScenes = listOf(
                TextMotionScene(type = TextMotionBlockType.STICK, label = "Mindset", title = "Confidence needs deep roots first", highlight = "deep roots", subtitle = "Confidence needs deep roots before anyone sees the branches.", emotion = CharacterEmotion.EMOTIONAL, durationSec = 4.4f),
                TextMotionScene(type = TextMotionBlockType.QUESTION, title = "Chasing applause or mastering craft?", highlight = "mastering craft", subtitle = "Are you chasing quick applause, or mastering your craft?", emotion = CharacterEmotion.NORMAL, durationSec = 4.2f),
                TextMotionScene(type = TextMotionBlockType.STICK, title = "Build the bridge before crossing", highlight = "the bridge", subtitle = "Take your time, stay steady, and build the bridge step by step.", emotion = CharacterEmotion.EMOTIONAL, durationSec = 4.4f),
                TextMotionScene(type = TextMotionBlockType.CTA, title = "Keep Growing Silently", highlight = "FOCUS", subtitle = "Keep growing silently, and let your work speak.", emotion = CharacterEmotion.HAPPY, durationSec = 3.8f)
            )
        )
    )

    fun findCharacterByNameOrId(query: String?): CharacterRig {
        val raw = query?.trim().orEmpty()
        val q = raw.lowercase()
        if (q.isBlank()) return characters.first()
        characters.firstOrNull { it.id.equals(q, true) || it.name.equals(q, true) }?.let { return it }

        val tokens = q.split(Regex("[\\s,.:;!?|()\\[\\]\\-]+")).filter { it.isNotBlank() }
        val hasExactMa = "ma" in tokens || raw == "মা" || "মা " in raw || " মা" in raw || "মায়ের" in raw || "মায়ের" in raw

        return when {
            "রফি" in raw || "রাফি" in raw -> characters.first { it.id == "rafi" }
            "মিনা" in raw || "মীনা" in raw || "meena" in q -> characters.first { it.id == "mina" }
            "সুমন" in raw || "sumon" in q -> characters.first { it.id == "sumon" }
            "mom" in q || "mother" in q || hasExactMa || "আম্মু" in raw || "আম্মা" in raw || "জননী" in raw || "ammu" in q || "amma" in q ->
                characters.first { it.id == "mother" }
            "dad" in q || "father" in q || "papa" in q || "বাবা" in raw || "আব্বু" in raw || "আব্বা" in raw || "পিতা" in raw || "baba" in tokens || "abbu" in q || "abba" in q ->
                characters.first { it.id == "father" }
            "grandma" in q || "দাদি" in raw || "দাদী" in raw || "নানি" in raw || "নানী" in raw || "dadi" in tokens || "nani" in tokens ->
                characters.first { it.id == "grandma" }
            "grandpa" in q || "elder" in q || "দাদা" in raw || "নানা" in raw || "বৃদ্ধ" in raw || "মুরুব্বি" in raw || "dada" in tokens || "nana" in tokens ->
                characters.first { it.id == "grandpa" }
            ("teach" in q && ("ms" in q || "miss" in q || "female" in q)) || "শিক্ষিকা" in raw || "ম্যাডাম" in raw || "মিস" in raw || "আপা" in raw ->
                characters.first { it.id == "teacherf" }
            "teach" in q || "sir" in tokens || "শিক্ষক" in raw || "স্যার" in raw || "মাস্টার" in raw || "ওস্তাদ" in raw || "রহমান" in raw ->
                characters.first { it.id == "teacher" }
            "doc" in q || "ডাক্তার" in raw || "চিকিৎসক" in raw || "করিম" in raw || "daktar" in q ->
                characters.first { it.id == "doctor" }
            "nurse" in q || "নার্স" in raw || "সেবিকা" in raw || "মায়া" in raw ->
                characters.first { it.id == "nurse" }
            "shop" in q || "store" in q || "দোকানদার" in raw || "দোকানী" in raw || "বিক্রেতা" in raw || "মহাজন" in raw || "তারেক" in raw || "dokandar" in q ->
                characters.first { it.id == "shopkeeper" }
            "farm" in q || "কৃষক" in raw || "চাষি" in raw || "হামিদ" in raw || "krishok" in q ->
                characters.first { it.id == "farmer" }
            "scien" in q || "বিজ্ঞানী" in raw || "গবেষক" in raw ->
                characters.first { it.id == "scientist" }
            "officer" in q || "police" in q || "inspector" in q || "পুলিশ" in raw || "অফিসার" in raw || "দারোগা" in raw ->
                characters.first { it.id == "officer" }
            "judge" in q || "magistrate" in q || "বিচারক" in raw || "জজ" in raw ->
                characters.first { it.id == "judge" }
            "reporter" in q || "journalist" in q || "সাংবাদিক" in raw || "রিপোর্টার" in raw ->
                characters.first { it.id == "reporter" }
            "chef" in q || "cook" in q || "বাবুর্চি" in raw || "রাঁধুনি" in raw ->
                characters.first { it.id == "chef" }
            "delivery" in q || "courier" in q || "ডেলিভারি" in raw || "পিওন" in raw ->
                characters.first { it.id == "delivery" }
            "worker" in q || "builder" in q || "শ্রমিক" in raw || "মিস্ত্রি" in raw || "বাবু" in raw ->
                characters.first { it.id == "worker" }
            "ছাত্রী" in raw || "নাদিয়া" in raw || "নাদিয়া" in raw || "nadia" in q ->
                characters.first { it.id == "student_girl" }
            "ছাত্র" in raw || "লিও" in raw || "student" in q ->
                characters.first { it.id == "student_boy" }
            "খোকা" in raw || "ছেলে" in raw || "বালক" in raw || "শিশু" in raw || "বাচ্চা" in raw || "boy" in tokens || "kid" in tokens ->
                characters.first { it.id == "kid_boy" }
            "মেয়ে" in raw || "মেয়ে" in raw || "খুকি" in raw || "বালিকা" in raw || "বোন" in raw || "আপু" in raw || "girl" in q || "she" in tokens || "her" in tokens || "mina" in q || "aria" in q || "lily" in q ->
                characters.firstOrNull { it.isFemale } ?: characters[1]
            else -> characters.first()
        }
    }

    fun detectBackgroundId(placeOrText: String): String {
        val raw = placeOrText.trim()
        val s = raw.lowercase()
        backgrounds.firstOrNull { it.id == s || it.name.lowercase() == s }?.let { return it.id }
        return when {
            "চায়ের" in raw || "চায়ের" in raw || "tea" in s || "cafe" in s || "cha stall" in s -> "tea_stall"
            "river" in s || "lake" in s || "water" in s || "নদী" in raw || "নদীর" in raw || "ঘাট" in raw || "পুকুর" in raw || "খাল" in raw || "জল" in raw || "nodi" in s -> "river"
            "school" in s || "campus" in s || "স্কুল" in raw || "বিদ্যালয়" in raw || "বিদ্যালয়" in raw || "পাঠশালা" in raw || "iskul" in s -> "school"
            "class" in s || "study" in s || "ক্লাস" in raw || "শ্রেণিকক্ষ" in raw || "পড়াশোনা" in raw || "পড়াশোনা" in raw || "ব্ল্যাকবোর্ড" in raw -> "classroom"
            "hospital" in s || "clinic" in s || "doctor" in s || "হাসপাতাল" in raw || "ক্লিনিক" in raw || "ডাক্তার" in raw || "ওষুধ" in raw || "রোগী" in raw -> "hospital"
            "market" in s || "bazaar" in s || "bazar" in s || "বাজার" in raw || "হাট" in raw || "মার্কেট" in raw -> "market"
            "shop" in s || "store" in s || "দোকান" in raw || "মুদি" in raw || "খাতা" in raw || "হিসাব" in raw || "dokan" in s -> "shop"
            "farm" in s || "cow" in s || "barn" in s || "খামার" in raw || "গোয়াল" in raw || "গোয়াল" in raw || "গরু" in raw || "ছাগল" in raw || "khamar" in s -> "farm"
            "forest" in s || "jungle" in s || "wood" in s || "tree" in s || "জঙ্গল" in raw || "বন" in raw || "বাগান" in raw || "গাছ" in raw || "বাঁশ" in raw -> "forest"
            "night" in s || "dark" in s || "midnight" in s || "moon" in s || "রাত" in raw || "রাত্রি" in raw || "অন্ধকার" in raw || "মধ্যরাত" in raw || "চাঁদ" in raw || "ভূত" in raw || "raat" in s -> "night_road"
            "kitchen" in s || "cook" in s || "রান্না" in raw || "চুলা" in raw || "রসুই" in raw -> "kitchen"
            "bed" in s || "sleep" in s || "শোবার" in raw || "বিছানা" in raw || "ঘুম" in raw || "বালিশ" in raw -> "bedroom"
            "living" in s || "sofa" in s || "বসার ঘর" in raw || "ড্রইং" in raw || "সোফা" in raw -> "living_room"
            "porch" in s || "veranda" in s || "বারান্দা" in raw || "দাওয়া" in raw || "দাওয়া" in raw -> "veranda"
            "office" in s || "desk" in s || "work" in s || "অফিস" in raw || "চাকরি" in raw || "ল্যাপটপ" in raw || "মিটিং" in raw -> "office"
            "city" in s || "street" in s || "road" in s || "শহর" in raw || "রাস্তা" in raw || "সড়ক" in raw || "সড়ক" in raw || "রাজপথ" in raw -> "city_street"
            "library" in s || "book" in s || "লাইব্রেরি" in raw || "গ্রন্থাগার" in raw || "বই" in raw -> "library"
            "bridge" in s || "সেতু" in raw || "ব্রিজ" in raw || "পুল" in raw || "সাঁকো" in raw -> "bridge"
            "station" in s || "train" in s || "স্টেশন" in raw || "রেল" in raw || "ট্রেন" in raw -> "station"
            "lab" in s || "science" in s || "ল্যাব" in raw || "গবেষণা" in raw || "বিজ্ঞান" in raw -> "lab"
            "field" in s || "wheat" in s || "মাঠ" in raw || "ক্ষেত" in raw || "ধান" in raw || "ফসল" in raw -> "field"
            "home" in s || "বাড়ি" in raw || "বাড়ি" in raw || "ঘর" in raw || "বাসা" in raw || "সংসার" in raw -> "home"
            "courtyard" in s || "উঠান" in raw || "আঙিনা" in raw -> "courtyard"
            "village" in s || "গ্রাম" in raw || "পাড়া" in raw || "পাড়া" in raw || "মহল্লা" in raw || "gram" in s -> "village"
            else -> "courtyard"
        }
    }
}
