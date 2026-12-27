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
        CharacterRig(
            id = "rafiq", name = "Rafiq", role = "Rural Lead",
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SIDE, hasMoustache = true,
            skinColor = Color(0xFFF3C9A3), hairColor = Color(0xFF1E1B18), shirtColor = Color(0xFF6B7D5C),
            secondaryColor = Color(0xFFC94039), pantsColor = Color(0xFF3E4B3C), shoeColor = Color(0xFF3E2E22),
            defaultDanceStyle = DanceStyle.FOLK
        ),
        CharacterRig(
            id = "sister_rupa", name = "Rupa", role = "Sister", isFemale = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN,
            skinColor = Color(0xFFF3C9A3), hairColor = Color(0xFF1E1B18), shirtColor = Color(0xFFE8EDE2),
            secondaryColor = Color(0xFF4E8E99), pantsColor = Color(0xFF4E8E99), shoeColor = Color(0xFF4E342E),
            defaultDanceStyle = DanceStyle.CLASSICAL
        ),
        CharacterRig(
            id = "elder_man", name = "Abdul Chacha", role = "Village Elder", isElder = true,
            outfitKind = OutfitKind.TUNIC, hairStyle = HairStyle.CAP, hasBeard = true, hasCap = true,
            skinColor = Color(0xFFE0BA96), hairColor = Color(0xFFA0A0A4), shirtColor = Color(0xFFF0EDE6),
            secondaryColor = Color(0xFFD9A943), lungiColor = Color(0xFF6E543D), pantsColor = Color(0xFF6E543D), shoeColor = Color(0xFF3E2E22)
        ),
        CharacterRig(
            id = "child_boy", name = "Babul", role = "Young Boy", isChild = true, scaleFactor = 0.72f,
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SIDE,
            skinColor = Color(0xFFF3C9A3), hairColor = Color(0xFF1E1B18), shirtColor = Color(0xFFE8C458),
            secondaryColor = Color(0xFFFAF6E6), pantsColor = Color(0xFF3A5678), shoeColor = Color(0xFF3E2E22)
        ),
        CharacterRig(
            id = "rafi", name = "Rafi", role = "Lead Hero",
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SPIKY, pattern = ClothingPattern.CHECK,
            skinColor = Color(0xFFF2B183), hairColor = Color(0xFF17202B), shirtColor = Color(0xFF35A852),
            secondaryColor = Color(0xFFDFF5DF), pantsColor = Color(0xFF17324F), shoeColor = Color(0xFF2456A6),
            defaultDanceStyle = DanceStyle.HIPHOP
        ),
        CharacterRig(
            id = "mina", name = "Mina", role = "Smart Lead", isFemale = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN,
            skinColor = Color(0xFFF4B98D), hairColor = Color(0xFF1B1220), shirtColor = Color(0xFFE91E63),
            secondaryColor = Color(0xFFFFD54F), pantsColor = Color(0xFF8E1450), shoeColor = Color(0xFF6A1B4D),
            defaultDanceStyle = DanceStyle.CLASSICAL
        ),
        CharacterRig(
            id = "sumon", name = "Sumon", role = "Best Friend",
            outfitKind = OutfitKind.HOODIE, hairStyle = HairStyle.SIDE,
            skinColor = Color(0xFFEAA06F), hairColor = Color(0xFF111827), shirtColor = Color(0xFF2F7DF6),
            secondaryColor = Color(0xFFBCD8FF), pantsColor = Color(0xFF263238), shoeColor = Color(0xFF37474F),
            defaultDanceStyle = DanceStyle.FREESTYLE
        ),
        CharacterRig(
            id = "nazma", name = "Nazma", role = "Entrepreneur", isFemale = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN, pattern = ClothingPattern.DOTS,
            skinColor = Color(0xFFF0B48C), hairColor = Color(0xFF241611), shirtColor = Color(0xFFC65B5B),
            secondaryColor = Color(0xFFF2C14E), pantsColor = Color(0xFFA94442), shoeColor = Color(0xFF6A1B4D),
            defaultDanceStyle = DanceStyle.FOLK
        ),
        CharacterRig(
            id = "shashuri", name = "Hena", role = "Elder Mother-in-Law", isFemale = true, isElder = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN, hasGlasses = true, scaleFactor = 0.88f,
            skinColor = Color(0xFFE8A678), hairColor = Color(0xFFECEFF1), shirtColor = Color(0xFFF7F7F2),
            secondaryColor = Color(0xFF2E7D5B), pantsColor = Color(0xFF2E7D5B), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "selim", name = "Selim", role = "Husband",
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SIDE, hasMoustache = true,
            skinColor = Color(0xFFD99568), hairColor = Color(0xFF1F2937), shirtColor = Color(0xFF0284C7),
            secondaryColor = Color(0xFFE0F2FE), pantsColor = Color(0xFF1E293B), shoeColor = Color(0xFF334155)
        ),
        CharacterRig(
            id = "chachi", name = "Chachi", role = "Neighbor Aunt", isFemale = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BRAID, pattern = ClothingPattern.STRIPES,
            skinColor = Color(0xFFE5A47A), hairColor = Color(0xFF20131F), shirtColor = Color(0xFFD97706),
            secondaryColor = Color(0xFFFEF3C7), pantsColor = Color(0xFF92400E), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "mother", name = "Mom", role = "Caring Mother", isFemale = true, isElder = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN,
            skinColor = Color(0xFFE8A678), hairColor = Color(0xFF5D4037), shirtColor = Color(0xFF7B1FA2),
            secondaryColor = Color(0xFFF3E5F5), pantsColor = Color(0xFF4A148C), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "father", name = "Dad", role = "Hardworking Father", isElder = true,
            outfitKind = OutfitKind.TUNIC, hairStyle = HairStyle.BALD, hasBeard = true,
            skinColor = Color(0xFFD99568), hairColor = Color(0xFFECEFF1), shirtColor = Color(0xFFEFEBE9),
            secondaryColor = Color(0xFFD7CCC8), pantsColor = Color(0xFF5D8AA8), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "grandma", name = "Grandma", role = "Wise Elder", isFemale = true, isElder = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN, hasGlasses = true, scaleFactor = 0.84f,
            skinColor = Color(0xFFE8A678), hairColor = Color(0xFFECEFF1), shirtColor = Color(0xFFF7F7F2),
            secondaryColor = Color(0xFFD7CCC8), pantsColor = Color(0xFFEFEBE9), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "grandpa", name = "Grandpa", role = "Village Elder", isElder = true,
            outfitKind = OutfitKind.TUNIC, hairStyle = HairStyle.CAP, hasBeard = true, hasGlasses = true, hasCap = true,
            skinColor = Color(0xFFC78D68), hairColor = Color(0xFFE5E7EB), shirtColor = Color(0xFFF3F4F6),
            secondaryColor = Color(0xFFE2E8F0), pantsColor = Color(0xFF475569), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "teacher", name = "Mr. Rahman", role = "Teacher",
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SIDE, hasGlasses = true, hasTie = true,
            skinColor = Color(0xFFE5A06D), hairColor = Color(0xFF263238), shirtColor = Color(0xFFFFF3E0),
            secondaryColor = Color(0xFFFFCC80), pantsColor = Color(0xFF37474F), shoeColor = Color(0xFF263238)
        ),
        CharacterRig(
            id = "teacherf", name = "Ms. Clara", role = "Educator", isFemale = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN, hasGlasses = true,
            skinColor = Color(0xFFF0AF82), hairColor = Color(0xFF1B1220), shirtColor = Color(0xFF00897B),
            secondaryColor = Color(0xFFFFECB3), pantsColor = Color(0xFF00695C), shoeColor = Color(0xFF004D40)
        ),
        CharacterRig(
            id = "doctor", name = "Dr. Karim", role = "Physician",
            outfitKind = OutfitKind.COAT, hairStyle = HairStyle.SIDE, hasGlasses = true, hasStethoscope = true,
            skinColor = Color(0xFFEAA06F), hairColor = Color(0xFF17202B), shirtColor = Color(0xFFFFFFFF),
            secondaryColor = Color(0xFFB3E5FC), pantsColor = Color(0xFF37474F), shoeColor = Color(0xFF263238)
        ),
        CharacterRig(
            id = "nurse", name = "Nurse Maya", role = "Healthcare", isFemale = true,
            outfitKind = OutfitKind.UNIFORM, hairStyle = HairStyle.BUN, hasCap = true,
            skinColor = Color(0xFFF2B183), hairColor = Color(0xFF20131F), shirtColor = Color(0xFFE3F2FD),
            secondaryColor = Color(0xFF90CAF9), pantsColor = Color(0xFF1565C0), shoeColor = Color(0xFFFFFFFF)
        ),
        CharacterRig(
            id = "shopkeeper", name = "Tariq", role = "Shopkeeper",
            outfitKind = OutfitKind.APRONS, hairStyle = HairStyle.SIDE, hasBeard = true,
            skinColor = Color(0xFFD99568), hairColor = Color(0xFF263238), shirtColor = Color(0xFFFFB300),
            secondaryColor = Color(0xFFFFE082), pantsColor = Color(0xFF4E342E), shoeColor = Color(0xFF3E2723)
        ),
        CharacterRig(
            id = "moneylender", name = "Mohajon", role = "Lender", isElder = true,
            outfitKind = OutfitKind.VEST, hairStyle = HairStyle.BALD, hasBeard = true, hasGlasses = true,
            skinColor = Color(0xFFD99568), hairColor = Color(0xFFECEFF1), shirtColor = Color(0xFFECEFF1),
            vestColor = Color(0xFF6D4C41), pantsColor = Color(0xFFEFEBE9), shoeColor = Color(0xFF3E2723)
        ),
        CharacterRig(
            id = "farmer", name = "Hamid", role = "Farmer",
            outfitKind = OutfitKind.LUNGI, hairStyle = HairStyle.CAP, hasCap = true,
            skinColor = Color(0xFFC97F52), hairColor = Color(0xFF111827), shirtColor = Color(0xFF7CB342),
            secondaryColor = Color(0xFFDCEDC8), lungiColor = Color(0xFF1565C0), pantsColor = Color(0xFF5D8AA8), shoeColor = Color(0xFF4E342E),
            defaultDanceStyle = DanceStyle.FOLK
        ),
        CharacterRig(
            id = "student_boy", name = "Leo", role = "Student", isChild = false, scaleFactor = 0.86f,
            outfitKind = OutfitKind.UNIFORM, hairStyle = HairStyle.SPIKY, hasTie = true,
            skinColor = Color(0xFFF0AA76), hairColor = Color(0xFF17202B), shirtColor = Color(0xFFFFFFFF),
            secondaryColor = Color(0xFF2F7DF6), pantsColor = Color(0xFF17324F), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "student_girl", name = "Nadia", role = "Student", isFemale = true, scaleFactor = 0.84f,
            outfitKind = OutfitKind.SALWAR, hairStyle = HairStyle.PONYTAIL,
            skinColor = Color(0xFFF4B98D), hairColor = Color(0xFF20131F), shirtColor = Color(0xFFFFFFFF),
            secondaryColor = Color(0xFF2F7DF6), pantsColor = Color(0xFF17324F), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "officer", name = "Inspector Roy", role = "Officer",
            outfitKind = OutfitKind.SUIT, hairStyle = HairStyle.SIDE, hasTie = true, hasCap = true,
            skinColor = Color(0xFFEAA06F), hairColor = Color(0xFF17202B), shirtColor = Color(0xFFECEFF1),
            secondaryColor = Color(0xFF90A4AE), pantsColor = Color(0xFF263238), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "police", name = "Officer Kabir", role = "Police",
            outfitKind = OutfitKind.SUIT, hairStyle = HairStyle.CAP, hasCap = true, hasMoustache = true,
            skinColor = Color(0xFFD99568), hairColor = Color(0xFF111827), shirtColor = Color(0xFF2456A6),
            secondaryColor = Color(0xFFFFD54F), pantsColor = Color(0xFF17324F), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "agri", name = "Officer Anika", role = "Agri Specialist", isFemale = true,
            outfitKind = OutfitKind.SALWAR, hairStyle = HairStyle.BUN, hasGlasses = true,
            skinColor = Color(0xFFF0B48C), hairColor = Color(0xFF20131F), shirtColor = Color(0xFF274C77),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFF1E3A8A), shoeColor = Color(0xFF263238)
        ),
        CharacterRig(
            id = "lawyer", name = "Advocate Sara", role = "Lawyer", isFemale = true,
            outfitKind = OutfitKind.COAT, hairStyle = HairStyle.BUN,
            skinColor = Color(0xFFF0B48C), hairColor = Color(0xFF20131F), shirtColor = Color(0xFF37474F),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFF263238), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "judge", name = "Justice Vance", role = "Magistrate", isElder = true,
            outfitKind = OutfitKind.COAT, hairStyle = HairStyle.BALD, hasGlasses = true, hasTie = true,
            skinColor = Color(0xFFE5A06D), hairColor = Color(0xFFECEFF1), shirtColor = Color(0xFF263238),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFF111827), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "scientist", name = "Dr. Nova", role = "Scientist", isFemale = true,
            outfitKind = OutfitKind.COAT, hairStyle = HairStyle.PONYTAIL, hasGlasses = true,
            skinColor = Color(0xFFE0AC86), hairColor = Color(0xFF312E81), shirtColor = Color(0xFFF1F5F9),
            secondaryColor = Color(0xFF38BDF8), pantsColor = Color(0xFF334155), shoeColor = Color(0xFF1E293B)
        ),
        CharacterRig(
            id = "delivery", name = "Sam", role = "Courier",
            outfitKind = OutfitKind.JACKET, hairStyle = HairStyle.CAP, hasCap = true,
            skinColor = Color(0xFFEAA06F), hairColor = Color(0xFF111827), shirtColor = Color(0xFFD95F4B),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFF37474F), shoeColor = Color(0xFF263238)
        ),
        CharacterRig(
            id = "chef", name = "Chef Omar", role = "Cook",
            outfitKind = OutfitKind.APRONS, hairStyle = HairStyle.CAP, hasCap = true, hasMoustache = true,
            skinColor = Color(0xFFD4966D), hairColor = Color(0xFF1C1917), shirtColor = Color(0xFFFFFFFF),
            pantsColor = Color(0xFF37474F), shoeColor = Color(0xFF111827)
        ),
        CharacterRig(
            id = "worker", name = "Babu", role = "Builder",
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.CAP, hasCap = true,
            skinColor = Color(0xFFCF8757), hairColor = Color(0xFF111827), shirtColor = Color(0xFFFB8500),
            secondaryColor = Color(0xFFFFE0B2), pantsColor = Color(0xFF37474F), shoeColor = Color(0xFF263238)
        ),
        CharacterRig(
            id = "workerf", name = "Rupa", role = "Artisan", isFemale = true,
            outfitKind = OutfitKind.SALWAR, hairStyle = HairStyle.BUN,
            skinColor = Color(0xFFE5A06D), hairColor = Color(0xFF1B1220), shirtColor = Color(0xFF8E24AA),
            secondaryColor = Color(0xFFF3E5F5), pantsColor = Color(0xFF4A148C), shoeColor = Color(0xFF6A1B9A)
        ),
        CharacterRig(
            id = "imam", name = "Imam", role = "Faith Elder",
            outfitKind = OutfitKind.TUNIC, hairStyle = HairStyle.CAP, hasCap = true, hasBeard = true,
            skinColor = Color(0xFFE5A06D), hairColor = Color(0xFF263238), shirtColor = Color(0xFFFFFFFF),
            secondaryColor = Color(0xFFE0F2F1), pantsColor = Color(0xFFFFFFFF), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "leader", name = "Chairman Hasan", role = "Leader", isElder = true,
            outfitKind = OutfitKind.VEST, hairStyle = HairStyle.SIDE, hasGlasses = true,
            skinColor = Color(0xFFE5A06D), hairColor = Color(0xFF263238), shirtColor = Color(0xFFFFFFFF),
            vestColor = Color(0xFF1E293B), pantsColor = Color(0xFF37474F), shoeColor = Color(0xFF263238)
        ),
        CharacterRig(
            id = "rickshaw", name = "Saju", role = "Driver",
            outfitKind = OutfitKind.LUNGI, hairStyle = HairStyle.CAP, hasCap = true,
            skinColor = Color(0xFFC97F52), hairColor = Color(0xFF111827), shirtColor = Color(0xFFFB8500),
            lungiColor = Color(0xFF00897B), pantsColor = Color(0xFF5D8AA8), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "boatman", name = "Majhi", role = "Boatman", isElder = true,
            outfitKind = OutfitKind.LUNGI, hairStyle = HairStyle.CAP, hasCap = true, hasBeard = true,
            skinColor = Color(0xFFC97F52), hairColor = Color(0xFFECEFF1), shirtColor = Color(0xFFEFEBE9),
            lungiColor = Color(0xFFB71C1C), pantsColor = Color(0xFF5D8AA8), shoeColor = Color(0xFF4E342E)
        ),
        CharacterRig(
            id = "kid_boy", name = "Toby", role = "Young Boy", isChild = true, scaleFactor = 0.72f,
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SPIKY,
            skinColor = Color(0xFFF0AA76), hairColor = Color(0xFF17202B), shirtColor = Color(0xFF00A878),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFF2456A6), shoeColor = Color(0xFFFB8500)
        ),
        CharacterRig(
            id = "kid_girl", name = "Lily", role = "Young Girl", isFemale = true, isChild = true, scaleFactor = 0.70f,
            outfitKind = OutfitKind.FROCK, hairStyle = HairStyle.PONYTAIL,
            skinColor = Color(0xFFF6BD8F), hairColor = Color(0xFF20131F), shirtColor = Color(0xFFFF80AB),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFFC2185B), shoeColor = Color(0xFFE91E63)
        ),
        CharacterRig(
            id = "reporter", name = "Aria", role = "Journalist", isFemale = true,
            outfitKind = OutfitKind.JACKET, hairStyle = HairStyle.LONG,
            skinColor = Color(0xFFE1AE88), hairColor = Color(0xFF2E1E17), shirtColor = Color(0xFF6366F1),
            secondaryColor = Color(0xFFE0E7FF), pantsColor = Color(0xFF1E1B4B), shoeColor = Color(0xFF1E1B4B)
        ),
        CharacterRig(
            id = "jamai", name = "Jamai", role = "Guest",
            outfitKind = OutfitKind.SHIRT, hairStyle = HairStyle.SIDE,
            skinColor = Color(0xFFF0B48C), hairColor = Color(0xFF17202B), shirtColor = Color(0xFF5B8FD6),
            secondaryColor = Color(0xFFFFFFFF), pantsColor = Color(0xFFF5F0E6), shoeColor = Color(0xFF37474F)
        ),
        CharacterRig(
            id = "bou", name = "Bride", role = "Bride", isFemale = true,
            outfitKind = OutfitKind.SAREE, hairStyle = HairStyle.BUN,
            skinColor = Color(0xFFF4B98D), hairColor = Color(0xFF1B1220), shirtColor = Color(0xFFC62828),
            secondaryColor = Color(0xFFFFD54F), pantsColor = Color(0xFF8E1414), shoeColor = Color(0xFF6A1B4D)
        )
    )

    val backgrounds: List<BackgroundSpec> = listOf(
        BackgroundSpec("courtyard", "Home Courtyard", "Village", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFFE3BD7F), Color(0xFFB03A2E)),
        BackgroundSpec("motherhouse", "Blue Cottage Yard", "Village", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFFE3BD7F), Color(0xFF4F81A8)),
        BackgroundSpec("village", "Green Village", "Village", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF57B93E), Color(0xFF1E9E4A)),
        BackgroundSpec("orchard", "Mango Orchard", "Nature", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF8FCE62), Color(0xFF2E7D32)),
        BackgroundSpec("storm", "Stormy Grove", "Nature", Color(0xFF1E293B), Color(0xFF475569), Color(0xFF7FAE56), Color(0xFF0F172A), isNight = true),
        BackgroundSpec("bamboo", "Bamboo Grove", "Nature", Color(0xFF2B6CB0), Color(0xFF90CDF4), Color(0xFF4C9A4C), Color(0xFF2E7D32)),
        BackgroundSpec("tea_stall", "Corner Tea Stall", "Town", Color(0xFFF59E0B), Color(0xFFFDE68A), Color(0xFF57B93E), Color(0xFFC0392B)),
        BackgroundSpec("market", "Open Bazaar", "Town", Color(0xFF35A7F5), Color(0xFFFEF3C7), Color(0xFF57B93E), Color(0xFFE91E8C)),
        BackgroundSpec("haat", "Village Haat", "Town", Color(0xFF38BDF8), Color(0xFFE0F2FE), Color(0xFFD9B878), Color(0xFFE63946)),
        BackgroundSpec("shop", "Shop / Pharmacy", "Town", Color(0xFFEEF3EE), Color(0xFFDCE7DC), Color(0xFFC9A86A), Color(0xFF1E7D4F), isIndoor = true),
        BackgroundSpec("grocery", "Grocery Store", "Town", Color(0xFF6D4C2F), Color(0xFF5A3E24), Color(0xFF8A6A45), Color(0xFFC9A227), isIndoor = true),
        BackgroundSpec("super", "Supermarket", "City", Color(0xFF0D3B5E), Color(0xFF123F63), Color(0xFFE8EEF2), Color(0xFF1565C0), isIndoor = true),
        BackgroundSpec("school", "School Campus", "Education", Color(0xFF35A7F5), Color(0xFFE8F7FF), Color(0xFF57B93E), Color(0xFFC0392B)),
        BackgroundSpec("classroom", "Classroom", "Education", Color(0xFFFEF9C3), Color(0xFFFEF08A), Color(0xFFCA8A04), Color(0xFF166534), isIndoor = true),
        BackgroundSpec("river_ghat", "River Ghat (Kheya)", "Village", Color(0xFF9AD0EA), Color(0xFFE7F5FA), Color(0xFF59A9CC), Color(0xFFC7BAAB)),
        BackgroundSpec("wood_desk", "Wood Desk Close-Up", "Indoor", Color(0xFF8F653E), Color(0xFF6E4E34), Color(0xFF8F653E), Color(0xFFDDE7D4), isIndoor = true),
        BackgroundSpec("interior_blue", "Somber Blue Room", "Indoor", Color(0xFF5B7394), Color(0xFF3B4756), Color(0xFF8F653E), Color(0xFFF5C852), isIndoor = true, isNight = true),
        BackgroundSpec("river", "Riverbank", "Nature", Color(0xFF35A7F5), Color(0xFFE8F7FF), Color(0xFF1D9BF0), Color(0xFF8D5524)),
        BackgroundSpec("pond", "Lotus Pond", "Nature", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF3D6B5E), Color(0xFFC39BD3)),
        BackgroundSpec("city_street", "City Avenue", "City", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF37474F), Color(0xFFFFD60A)),
        BackgroundSpec("hospital", "City Hospital", "Indoor", Color(0xFFE8F6F8), Color(0xFFD2ECF0), Color(0xFFB2DFDB), Color(0xFF00897B), isIndoor = true),
        BackgroundSpec("bank", "Bank Building", "City", Color(0xFF35A7F5), Color(0xFFE8F7FF), Color(0xFF57B93E), Color(0xFF1565C0)),
        BackgroundSpec("mosque", "Mosque Courtyard", "Community", Color(0xFF35A7F5), Color(0xFFE8F7FF), Color(0xFF57B93E), Color(0xFF00897B)),
        BackgroundSpec("factory", "Garment Factory", "City", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF57B93E), Color(0xFF00838F)),
        BackgroundSpec("office", "Modern Office", "City", Color(0xFFDBEAFE), Color(0xFFBFDBFE), Color(0xFFD9A05B), Color(0xFF1565C0), isIndoor = true),
        BackgroundSpec("agrioffice", "Advisory Office", "Indoor", Color(0xFFD9EAD9), Color(0xFFC8E0C8), Color(0xFFC8A165), Color(0xFF2E7D5B), isIndoor = true),
        BackgroundSpec("court", "Courtroom", "Indoor", Color(0xFFE8DCC3), Color(0xFFDAD0B6), Color(0xFFC8A165), Color(0xFF8D5A2B), isIndoor = true),
        BackgroundSpec("policestation", "Police Station", "Indoor", Color(0xFFD9EAD9), Color(0xFFCBD9CB), Color(0xFFC8A165), Color(0xFF274C77), isIndoor = true),
        BackgroundSpec("union", "Civic Center", "Town", Color(0xFF35A7F5), Color(0xFFE8F7FF), Color(0xFFE3BD7F), Color(0xFF2E7D5B)),
        BackgroundSpec("home", "Cozy Home", "Indoor", Color(0xFFF3D9B8), Color(0xFFE8C49A), Color(0xFFD9A05B), Color(0xFF6A4C93), isIndoor = true),
        BackgroundSpec("living_room", "Living Room", "Indoor", Color(0xFFF3E2B8), Color(0xFFEAD4A4), Color(0xFFC98D5F), Color(0xFF7B4B94), isIndoor = true),
        BackgroundSpec("bedroom", "Bedroom", "Indoor", Color(0xFFF3D9B8), Color(0xFFE6C6A0), Color(0xFFD9A05B), Color(0xFF5E35B1), isIndoor = true),
        BackgroundSpec("kitchen", "Warm Kitchen", "Indoor", Color(0xFFE8EEF2), Color(0xFFD6E0E8), Color(0xFFC8A165), Color(0xFFE65100), isIndoor = true),
        BackgroundSpec("veranda", "Front Veranda", "Indoor", Color(0xFFE8CFA8), Color(0xFFDCC094), Color(0xFFCBB28A), Color(0xFF8FA3B0), isIndoor = true),
        BackgroundSpec("storeroom", "Pantry & Jars", "Indoor", Color(0xFFE0AA72), Color(0xFFD3985E), Color(0xFFC98D5F), Color(0xFF8D5A2B), isIndoor = true),
        BackgroundSpec("field", "Golden Rice Field", "Nature", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF8BC34A), Color(0xFFFDD835)),
        BackgroundSpec("roof", "City Rooftop", "City", Color(0xFF35A7F5), Color(0xFFA8DCFF), Color(0xFF78909C), Color(0xFF4527A0)),
        BackgroundSpec("station", "Railway Station", "City", Color(0xFF35A7F5), Color(0xFFE8F7FF), Color(0xFF546E7A), Color(0xFFB03A2E)),
        BackgroundSpec("stage", "Ceremony Stage", "Indoor", Color(0xFF7A1030), Color(0xFF5E0B24), Color(0xFFE8C39A), Color(0xFFF9C81C), isIndoor = true),
        BackgroundSpec("forest", "Deep Forest", "Nature", Color(0xFF065F46), Color(0xFF34D399), Color(0xFF14532D), Color(0xFF65A30D)),
        BackgroundSpec("night_road", "Moonlit Road", "Night", Color(0xFF0B1035), Color(0xFF27306E), Color(0xFF17351F), Color(0xFFF7E8A0), isNight = true),
        BackgroundSpec("farm", "Dairy Farm", "Village", Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFF57B93E), Color(0xFFB45309)),
        BackgroundSpec("bridge", "River Bridge", "Nature", Color(0xFFFB923C), Color(0xFFFDE68A), Color(0xFF0369A1), Color(0xFF64748B)),
        BackgroundSpec("library", "Quiet Library", "Education", Color(0xFFFEF3C7), Color(0xFFFDE68A), Color(0xFF78350F), Color(0xFF92400E), isIndoor = true),
        BackgroundSpec("lab", "Science Lab", "Education", Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF334155), Color(0xFF38BDF8), isIndoor = true)
    )

    val propNames = listOf(
        "Ledger Book", "Savings Jar", "Three Envelopes", "Growth Chart", "Month Calendar",
        "Hospital Bill", "Cash Stack", "Comparison Card", "Rules Board", "Smartphone"
    )

    val animalNames = listOf(
        "Chicken", "Cow", "Goat", "Cat", "Dog", "Cockroach", "Rabbit", "Tiger",
        "Lion", "Elephant", "Monkey", "Horse", "Duck", "Owl", "Sparrow", "Peacock",
        "Fish", "Frog", "Turtle", "Butterfly", "Bee"
    )

    val vehicleNames = listOf(
        "Bicycle", "Rickshaw", "Bus", "Truck", "Boat", "Car", "Train", "Ambulance"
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
            stats: Everything Inside One Studio | One Studio | 40 Characters, 42 Scenes, MP4 Export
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
            stick: Confidence needs deep roots first | roots
            stick: Every setback builds momentum on the hill | skate
            stick: Learn from mistakes instead of falling | bridge
            stick: Discipline climbs higher than hype | ladder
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
            id = "bangla_rural_story",
            title = "ভাঙা বাড়ির চিঠি",
            genre = StoryGenre.LIFE,
            aspectRatio = AspectRatio.RATIO_16_9,
            mode = VideoMode.CARTOON_2D,
            summary = "Flagship Bangla Rural Story (16:9): Day courtyard, Sunset two-shot dialogue, Storm rain, Bengali year jump, Stamp deed close-up, River Ghat & Starry Navy Outro.",
            scenes = listOf(
                CartoonScene(
                    chapter = "পর্ব ১",
                    speaker = "Rafiq",
                    text = "চার বছর পর আজ আবার এই পুরোনো উঠানে পা রাখলাম।",
                    voiceText = "চার বছর পর... আজ আবার এই পুরোনো উঠানে পা রাখলাম।",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "courtyard",
                    timeOfDay = TimeOfDay.DAY,
                    durationSec = 4.6f,
                    template = SceneTemplateKind.COURTYARD,
                    transition = SceneTransition.CROSS_DISSOLVE,
                    props = listOf("kalash", "trunk"),
                    actors = listOf(
                        ActorSpec("rafiq", "Rafiq", 0.34f, action = CharacterAction.WALK, emotion = CharacterEmotion.EMOTIONAL),
                        ActorSpec("child_boy", "Babul", 0.68f, action = CharacterAction.WAVE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    )
                ),
                CartoonScene(
                    chapter = "পর্ব ১",
                    speaker = "Rupa",
                    text = "ভাইয়া, বাবা যাওয়ার আগে এই দলিলটা আমার হাতে রেখে গিয়েছিলেন।",
                    voiceText = "ভাইয়া... বাবা যাওয়ার আগে এই দলিলটা আমার হাতে রেখে গিয়েছিলেন।",
                    emotion = CharacterEmotion.SAD,
                    bgId = "courtyard",
                    timeOfDay = TimeOfDay.SUNSET,
                    durationSec = 5.0f,
                    template = SceneTemplateKind.TWO_SHOT,
                    transition = SceneTransition.CROSS_DISSOLVE,
                    props = listOf("kalash", "lantern"),
                    actors = listOf(
                        ActorSpec("sister_rupa", "Rupa", 0.34f, action = CharacterAction.TALK, emotion = CharacterEmotion.SAD),
                        ActorSpec("rafiq", "Rafiq", 0.68f, action = CharacterAction.IDLE, emotion = CharacterEmotion.WORRIED, facingLeft = true)
                    )
                ),
                CartoonScene(
                    chapter = "পর্ব ১",
                    speaker = "Narrator",
                    text = "সেই রাতে কালবৈশাখী ঝড়ে পুরো গ্রাম ভেসে যাওয়ার উপক্রম হলো।",
                    voiceText = "সেই রাতে কালবৈশাখী ঝড়ে... পুরো গ্রাম ভেসে যাওয়ার উপক্রম হলো।",
                    emotion = CharacterEmotion.FEAR,
                    bgId = "courtyard",
                    timeOfDay = TimeOfDay.RAIN,
                    durationSec = 4.4f,
                    template = SceneTemplateKind.STORM_RAIN,
                    transition = SceneTransition.CROSS_DISSOLVE,
                    props = listOf("lantern", "flood"),
                    sfxTags = listOf("rain", "thunder"),
                    actors = listOf(
                        ActorSpec("elder_man", "Abdul Chacha", 0.50f, action = CharacterAction.CARRY, emotion = CharacterEmotion.WORRIED)
                    )
                ),
                CartoonScene(
                    chapter = "পর্ব ২",
                    speaker = "Narrator",
                    text = "সময় থেমে থাকেনি, বদলে গেছে চারটি বছর।",
                    voiceText = "সময় থেমে থাকেনি... বদলে গেছে চারটি বছর।",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "river_ghat",
                    timeOfDay = TimeOfDay.NIGHT,
                    durationSec = 3.8f,
                    template = SceneTemplateKind.YEAR_COUNTER,
                    transition = SceneTransition.DIP_TO_BLACK,
                    yearFrom = "2021",
                    yearTo = "2025"
                ),
                CartoonScene(
                    chapter = "পর্ব ২",
                    speaker = "Narrator",
                    text = "পুরোনো স্ট্যাম্প কাগজের কোণে আজও বাবার স্বাক্ষর অক্ষত আছে।",
                    voiceText = "পুরোনো স্ট্যাম্প কাগজের কোণে... আজও বাবার স্বাক্ষর অক্ষত আছে।",
                    emotion = CharacterEmotion.SURPRISE,
                    bgId = "wood_desk",
                    durationSec = 4.8f,
                    template = SceneTemplateKind.DOCUMENT_CLOSEUP,
                    transition = SceneTransition.HARD_CUT,
                    documentTitle = "জমির দলিল ও অঙ্গীকারনামা",
                    documentBody = "আমার অবর্তমানে এই ভিটেমাটি ও পুকুর রফিক ও রূপার যৌথ নামে সংরক্ষিত থাকিবে।"
                ),
                CartoonScene(
                    chapter = "পর্ব ২",
                    speaker = "Rafiq",
                    text = "আর কখনো দূরে যাবো না রূপা, এই নদীর ঘাটই আমাদের ঠিকানা।",
                    voiceText = "আর কখনো দূরে যাবো না রূপা... এই নদীর ঘাটই আমাদের ঠিকানা।",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "river_ghat",
                    timeOfDay = TimeOfDay.SUNSET,
                    durationSec = 5.0f,
                    template = SceneTemplateKind.RIVER_GHAT,
                    transition = SceneTransition.CROSS_DISSOLVE,
                    props = listOf("bag"),
                    actors = listOf(
                        ActorSpec("rafiq", "Rafiq", 0.34f, action = CharacterAction.TALK, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("sister_rupa", "Rupa", 0.66f, action = CharacterAction.IDLE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Narrator",
                    text = "সম্পর্ক ভেঙে গেলেও ভালোবাসার স্মৃতি কখনো মরে না।",
                    voiceText = "এই গল্পটি আপনার কেমন লাগলো, কমেন্টে জানিয়ে দিন।",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "courtyard",
                    durationSec = 5.0f,
                    template = SceneTemplateKind.END_CARD,
                    transition = SceneTransition.DIP_TO_BLACK,
                    endCardCta = "এই গল্পটি আপনার কেমন লাগলো?",
                    endCardQuote = "সম্পর্ক ভেঙে গেলেও ভালোবাসার স্মৃতি কখনো মরে না।\nপরবর্তী পর্ব দেখতে সাবস্ক্রাইব করুন।"
                )
            )
        ),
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
                    timeLabel = "Early Morning",
                    actors = listOf(
                        ActorSpec("student_boy", "Leo", 0.34f, action = CharacterAction.WALK),
                        ActorSpec("student_girl", "Nadia", 0.66f, action = CharacterAction.WALK, facingLeft = true)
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
                        ActorSpec("rafi", "Rafi", 0.24f, action = CharacterAction.POINT, emotion = CharacterEmotion.EXCITED),
                        ActorSpec("worker", "Babu", 0.54f, action = CharacterAction.CARRY),
                        ActorSpec("farmer", "Hamid", 0.80f, action = CharacterAction.WAVE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    animals = listOf("Chicken")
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
                        ActorSpec("teacherf", "Ms. Clara", 0.34f, action = CharacterAction.CLAP, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("student_boy", "Leo", 0.58f, action = CharacterAction.DANCE, emotion = CharacterEmotion.HAPPY, danceStyle = DanceStyle.FOLK),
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
                    bgId = "grocery",
                    durationSec = 2.6f
                ),
                CartoonScene(
                    speaker = "Tariq",
                    text = "Five thousand saved this month, Mina. Every penny is written clearly in our book.",
                    voiceText = "Five thousand saved this month, Mina. Every penny is written clearly in our book.",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "grocery",
                    durationSec = 5.4f,
                    cameraShot = CameraShot.MEDIUM,
                    actors = listOf(
                        ActorSpec("shopkeeper", "Tariq", 0.34f, action = CharacterAction.WRITE, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("mina", "Mina", 0.62f, action = CharacterAction.IDLE, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    motionGraphic = MotionGraphicCard(
                        headline = "Monthly Balance",
                        moneyBadge = "$5,000 Saved",
                        panelTitle = "Shop Ledger",
                        kind = MotionPanelKind.NOTEBOOK,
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
                    bgId = "haat",
                    durationSec = 5.2f,
                    cameraShot = CameraShot.WIDE,
                    actors = listOf(
                        ActorSpec("mina", "Mina", 0.35f, action = CharacterAction.TALK, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("shopkeeper", "Tariq", 0.68f, action = CharacterAction.COUNT, emotion = CharacterEmotion.HAPPY, facingLeft = true)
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
                        ActorSpec("mother", "Mom", 0.36f, action = CharacterAction.GIVE, emotion = CharacterEmotion.EMOTIONAL),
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
                    timeLabel = "Months Later",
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
                    bgId = "bamboo",
                    durationSec = 2.6f,
                    timeOfDay = TimeOfDay.NIGHT
                ),
                CartoonScene(
                    speaker = "Sumon",
                    text = "Did you hear that? Something is walking behind the bamboo grove...",
                    voiceText = "Did you hear that?... Something is walking behind the bamboo grove...",
                    emotion = CharacterEmotion.FEAR,
                    bgId = "bamboo",
                    durationSec = 5.2f,
                    cameraShot = CameraShot.MEDIUM,
                    timeOfDay = TimeOfDay.NIGHT,
                    cameraEffect = CameraEffect.VIGNETTE,
                    actors = listOf(
                        ActorSpec("sumon", "Sumon", 0.42f, action = CharacterAction.SHOCK, emotion = CharacterEmotion.FEAR),
                        ActorSpec("rafi", "Rafi", 0.68f, action = CharacterAction.IDLE, emotion = CharacterEmotion.WORRIED, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Rafi",
                    text = "Hold the lantern steady! It's just Grandpa's lost calf looking for shelter!",
                    voiceText = "Hold the lantern steady! It's just Grandpa's lost calf looking for shelter!",
                    emotion = CharacterEmotion.SURPRISE,
                    bgId = "storm",
                    durationSec = 5.0f,
                    cameraShot = CameraShot.WIDE,
                    timeOfDay = TimeOfDay.RAIN,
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
                        ActorSpec("sumon", "Sumon", 0.36f, action = CharacterAction.HIPS, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("mina", "Mina", 0.68f, action = CharacterAction.CROSSED, emotion = CharacterEmotion.NORMAL, facingLeft = true)
                    )
                ),
                CartoonScene(
                    speaker = "Mina",
                    text = "Oh really? Look right next to your shoe—a flying cockroach!",
                    voiceText = "Oh really? Look right next to your shoe—a flying cockroach!",
                    emotion = CharacterEmotion.SURPRISE,
                    bgId = "kitchen",
                    durationSec = 4.4f,
                    actors = listOf(
                        ActorSpec("mina", "Mina", 0.35f, action = CharacterAction.POINT, emotion = CharacterEmotion.SURPRISE),
                        ActorSpec("sumon", "Sumon", 0.68f, action = CharacterAction.SHOCK, emotion = CharacterEmotion.FEAR, facingLeft = true)
                    ),
                    animals = listOf("Cockroach")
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
                    bgId = "orchard",
                    durationSec = 5.0f,
                    actors = listOf(
                        ActorSpec("farmer", "Hamid", 0.35f, action = CharacterAction.TALK, emotion = CharacterEmotion.HAPPY),
                        ActorSpec("nazma", "Nazma", 0.66f, action = CharacterAction.CARRY, emotion = CharacterEmotion.HAPPY, facingLeft = true)
                    ),
                    motionGraphic = MotionGraphicCard(
                        headline = "Farm Growth",
                        panelTitle = "Annual Progress",
                        kind = MotionPanelKind.CHART,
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
            summary = "Golden Stick figure motivational video with animated roots, hill skate, bridge & moon ladder.",
            motionTheme = TextMotionTheme.GOLD_STICK,
            motionScenes = listOf(
                TextMotionScene(type = TextMotionBlockType.STICK, label = "Mindset", title = "Confidence needs deep roots first", highlight = "roots", subtitle = "Confidence needs deep roots before anyone sees the branches.", emotion = CharacterEmotion.EMOTIONAL, durationSec = 4.4f, iconHint = "roots"),
                TextMotionScene(type = TextMotionBlockType.STICK, title = "Rise faster after every stumble", highlight = "skate", subtitle = "Every dip teaches momentum to climb higher on the slope.", emotion = CharacterEmotion.EXCITED, durationSec = 4.2f, iconHint = "skate"),
                TextMotionScene(type = TextMotionBlockType.STICK, title = "Build the bridge before crossing", highlight = "bridge", subtitle = "Take your time, stay steady, and build the bridge step by step.", emotion = CharacterEmotion.EMOTIONAL, durationSec = 4.4f, iconHint = "bridge"),
                TextMotionScene(type = TextMotionBlockType.STICK, title = "Discipline reaches the moon", highlight = "ladder", subtitle = "Keep climbing calmly every day until your craft shines.", emotion = CharacterEmotion.HAPPY, durationSec = 4.2f, iconHint = "ladder")
            )
        )
    )

    fun normalizeMatchText(input: String): String {
        if (input.isEmpty()) return ""
        return input
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            // Compose common decomposed Bangla nukta characters keyboard variants
            .replace("\u09AF\u09BC", "\u09DF") // য়
            .replace("\u09A1\u09BC", "\u09DC") // ড়
            .replace("\u09A2\u09BC", "\u09DD") // ঢ়
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private val castKeywords: List<Pair<String, String>> = listOf(
        // Leads & Family
        "rafiq" to "rafiq", "rafiq" to "রফিক", "rafiq" to "ভাইয়া", "rafiq" to "ভাইয়া",
        "sister_rupa" to "sister_rupa", "sister_rupa" to "রূপা", "sister_rupa" to "রুপা", "sister_rupa" to "বোন",
        "elder_man" to "elder_man", "elder_man" to "abdul", "elder_man" to "আব্দুল", "elder_man" to "চাচা",
        "child_boy" to "child_boy", "child_boy" to "babul", "child_boy" to "বাবুল",
        "rafi" to "rafi", "rafi" to "রফি", "rafi" to "রাফি", "rafi" to "hero", "rafi" to "boy",
        "mina" to "mina", "mina" to "মিনা", "mina" to "meena", "mina" to "মীনা",
        "sumon" to "sumon", "sumon" to "সুমন", "sumon" to "friend", "sumon" to "বন্ধু",
        "nazma" to "nazma", "nazma" to "নাজমা", "nazma" to "নাসিমা", "nazma" to "নাজমা আপা",
        "shashuri" to "hena", "shashuri" to "shashuri", "shashuri" to "হেনা", "shashuri" to "শাশুড়ি", "shashuri" to "শাশুড়ি",
        "selim" to "selim", "selim" to "সেলিম", "selim" to "husband", "selim" to "স্বামী",
        "chachi" to "chachi", "chachi" to "চাচি", "chachi" to "চাচী", "chachi" to "খালা", "chachi" to "aunt",
        "mother" to "mother", "mother" to "mom", "mother" to "mama", "mother" to "আম্মু", "mother" to "আম্মা", "mother" to "মা", "mother" to "মায়ের", "mother" to "মায়ের", "mother" to "মাকে",
        "father" to "father", "father" to "dad", "father" to "আব্বু", "father" to "আব্বা", "father" to "বাবা", "father" to "baba",
        "grandma" to "grandma", "grandma" to "grandmother", "grandma" to "দাদি", "grandma" to "দাদী", "grandma" to "নানি", "grandma" to "নানী", "grandma" to "বুড়ি",
        "grandpa" to "grandpa", "grandpa" to "grandfather", "grandpa" to "দাদা", "grandpa" to "নানা", "grandpa" to "বুড়ো",
        "jamai" to "jamai", "jamai" to "জামাই", "jamai" to "বরের", "jamai" to "বর", "jamai" to "groom",
        "bou" to "bou", "bou" to "bride", "bou" to "বউ", "bou" to "কনে",
        // Educators & Students
        "teacher" to "mr. rahman", "teacher" to "rahman", "teacher" to "teacher", "teacher" to "sir", "teacher" to "শিক্ষক", "teacher" to "মাস্টার", "teacher" to "স্যার", "teacher" to "রহমান",
        "teacherf" to "clara", "teacherf" to "madam", "teacherf" to "শিক্ষিকা", "teacherf" to "আপা", "teacherf" to "ম্যাডাম",
        "student_boy" to "leo", "student_boy" to "ছাত্র", "student_boy" to "student", "student_boy" to "লিও",
        "student_girl" to "nadia", "student_girl" to "ছাত্রী", "student_girl" to "নাদিয়া", "student_girl" to "সাদিয়া",
        // Medical
        "doctor" to "dr. karim", "doctor" to "karim", "doctor" to "doctor", "doctor" to "physician", "doctor" to "ডাক্তার", "doctor" to "চিকিৎসক", "doctor" to "করিম",
        "nurse" to "maya", "nurse" to "nurse", "nurse" to "নার্স", "nurse" to "মায়া",
        // Commerce & Rural
        "shopkeeper" to "shopkeeper", "shopkeeper" to "tariq", "shopkeeper" to "দোকানদার", "shopkeeper" to "দোকানি", "shopkeeper" to "বিক্রেতা", "shopkeeper" to "তারিক", "shopkeeper" to "রহিম",
        "moneylender" to "mohajon", "moneylender" to "lender", "moneylender" to "মহাজন",
        "farmer" to "farmer", "farmer" to "hamid", "farmer" to "কৃষক", "farmer" to "চাষি", "farmer" to "হামিদ", "farmer" to "করিম চাচা",
        // Civic & Law & Science
        "officer" to "inspector roy", "officer" to "inspector", "officer" to "ইন্সপেক্টর", "officer" to "অফিসার",
        "police" to "kabir", "police" to "police", "police" to "constable", "police" to "পুলিশ", "police" to "দারোগা", "police" to "কবির",
        "agri" to "anika", "agri" to "কৃষি কর্মকর্তা", "agri" to "কৃষি অফিসার", "agri" to "অনিকা",
        "lawyer" to "sara", "lawyer" to "lawyer", "lawyer" to "advocate", "lawyer" to "উকিল", "lawyer" to "আইনজীবী", "lawyer" to "সারা",
        "judge" to "judge", "judge" to "justice", "judge" to "vance", "judge" to "বিচারক", "judge" to "জজ",
        "scientist" to "nova", "scientist" to "scientist", "scientist" to "বিজ্ঞানী", "scientist" to "গবেষক",
        // Workers & Drivers & Kids & Media
        "delivery" to "sam", "delivery" to "courier", "delivery" to "delivery", "delivery" to "ডেলিভারি",
        "chef" to "chef", "chef" to "omar", "chef" to "cook", "chef" to "বাবুর্চি", "chef" to "রাঁধুনি",
        "worker" to "babu", "worker" to "builder", "worker" to "শ্রমিক", "worker" to "মিস্ত্রি", "worker" to "বাবু",
        "workerf" to "rupa", "workerf" to "artisan", "workerf" to "রুপা", "workerf" to "কর্মী",
        "imam" to "imam", "imam" to "হুজুর", "imam" to "ইমাম", "imam" to "মাওলানা",
        "leader" to "chairman", "leader" to "hasan", "leader" to "চেয়ারম্যান", "leader" to "মেম্বার", "leader" to "নেতা",
        "rickshaw" to "saju", "rickshaw" to "rickshaw", "rickshaw" to "রিকশাওয়ালা", "rickshaw" to "চালক", "rickshaw" to "সাজু",
        "boatman" to "majhi", "boatman" to "boatman", "boatman" to "মাঝি",
        "kid_boy" to "toby", "kid_boy" to "খোকা", "kid_boy" to "শিশু", "kid_boy" to "বাচ্চা", "kid_boy" to "টবি",
        "kid_girl" to "lily", "kid_girl" to "খুকি", "kid_girl" to "মেয়ে", "kid_girl" to "লিলি",
        "reporter" to "aria", "reporter" to "reporter", "reporter" to "journalist", "reporter" to "সাংবাদিক", "reporter" to "আরিয়া"
    )

    private fun isWordBoundaryChar(ch: Char): Boolean =
        ch.isWhitespace() || ch in ",.:;!?|()[]{}\"'`—–-/<>\\।৳$"

    private fun findKeywordIndex(rawNorm: String, lowerNorm: String, kw: String): Int {
        if (kw.isBlank()) return -1
        val kwNorm = normalizeMatchText(kw)
        val kwLower = kwNorm.lowercase()
        val isAsciiOnly = kwLower.all { it in 'a'..'z' || it == ' ' || it == '\'' || it == '-' }

        if (kwNorm == "মা") {
            val m = Regex("(^|[\\s,.:;!?।(\"'—-])মা(কে|য়ের|য়েরা|য়েরও|র|ও|[\\s,.:;!?।)\"'—-]|$)").find(rawNorm)
            return if (m != null) {
                val idx = rawNorm.indexOf("মা", m.range.first)
                idx
            } else -1
        }

        if (isAsciiOnly) {
            // Strict word-boundary regex for English/Banglish so e.g. "car" never hits "scared"/"care", "tea" never hits "teacher"
            val escaped = Regex.escape(kwLower)
            val pattern = if (' ' in kwLower) {
                Regex("(?<![a-z0-9])$escaped(?:s|'s)?(?![a-z0-9])")
            } else {
                Regex("(?<![a-z0-9])$escaped(?:s|es|ed|ing|'s)?(?![a-z0-9])")
            }
            return pattern.find(lowerNorm)?.range?.first ?: -1
        }

        // Bangla / non-ASCII boundary-aware search (require boundary before keyword start)
        var searchFrom = 0
        while (searchFrom < rawNorm.length) {
            val idx = rawNorm.indexOf(kwNorm, startIndex = searchFrom)
            if (idx < 0) return -1
            val startOk = idx == 0 || isWordBoundaryChar(rawNorm[idx - 1])
            // Short <=3 char Bangla words also require boundary/inflection after to avoid splitting unrelated words
            val endPos = idx + kwNorm.length
            val endOk = if (kwNorm.length <= 3) {
                endPos >= rawNorm.length || isWordBoundaryChar(rawNorm[endPos]) ||
                    rawNorm[endPos] in setOf('ে', 'র', 'য়', 'ত', 'া', 'ি', 'ু', 'স') ||
                    rawNorm.substring(endPos).startsWith("ের") ||
                    rawNorm.substring(endPos).startsWith("কে") ||
                    rawNorm.substring(endPos).startsWith("তে") ||
                    rawNorm.substring(endPos).startsWith("টা") ||
                    rawNorm.substring(endPos).startsWith("টি") ||
                    rawNorm.substring(endPos).startsWith("য়ে")
            } else true
            if (startOk && endOk) return idx
            searchFrom = idx + 1
        }
        return -1
    }

    fun findCharacterByNameOrId(query: String?): CharacterRig {
        val raw = normalizeMatchText(query.orEmpty())
        val q = raw.lowercase()
        if (q.isBlank()) return characters.first()
        characters.firstOrNull { it.id.equals(q, true) || normalizeMatchText(it.name).equals(raw, true) }?.let { return it }

        var bestId: String? = null
        var bestScore = Int.MIN_VALUE
        var bestIdx = Int.MAX_VALUE
        for ((id, kw) in castKeywords) {
            val idx = findKeywordIndex(raw, q, kw)
            if (idx >= 0) {
                // Prefer longer specific role/name match at earlier appearance
                val score = kw.length * 8 - idx / 4
                if (score > bestScore || (score == bestScore && idx < bestIdx)) {
                    bestScore = score
                    bestIdx = idx
                    bestId = id
                }
            }
        }
        return characters.firstOrNull { it.id == bestId } ?: characters.first()
    }

    private val genericRoleKeywords: Set<String> = setOf(
        "hero", "boy", "friend", "officer", "inspector", "police", "constable",
        "leader", "babu", "builder", "artisan", "courier", "delivery", "cook",
        "chairman", "member", "student", "physician", "doctor", "nurse", "lawyer",
        "advocate", "judge", "justice", "scientist", "reporter", "journalist",
        "driver", "boatman", "farmer", "shopkeeper", "lender", "aunt", "husband",
        "groom", "bride", "sir", "madam", "teacher", "mom", "dad", "baba"
    )

    fun findAllCharactersInText(
        text: String,
        excludeIds: Set<String> = emptySet(),
        limit: Int = 4,
        allowRoleWords: Boolean = true
    ): List<CharacterRig> {
        val raw = normalizeMatchText(text)
        val q = raw.lowercase()
        val earliestById = mutableMapOf<String, Int>()
        for ((id, kw) in castKeywords) {
            if (id in excludeIds) continue
            if (!allowRoleWords && kw.lowercase() in genericRoleKeywords) continue
            val idx = findKeywordIndex(raw, q, kw)
            if (idx >= 0) {
                val prev = earliestById[id]
                if (prev == null || idx < prev) earliestById[id] = idx
            }
        }
        return earliestById.entries
            .sortedBy { it.value }
            .map { it.key }
            .take(limit)
            .mapNotNull { id -> characters.firstOrNull { it.id == id } }
    }

    /**
     * Ported & upgraded from HTML `BGKEY` + `MX2_BGKEY` + `detectBg(t)`:
     * Combines specificity length + destination/location prepositions ("from X went to Y" -> Y!) + earliest position.
     */
    private val bgKeywords: List<Pair<String, String>> = listOf(
        // Specific civic / interior / outdoor cues (Bangla + English + Banglish)
        "agrioffice" to "কৃষি অফিস", "agrioffice" to "advisory office", "agrioffice" to "agri office",
        "union" to "ইউনিয়ন পরিষদ", "union" to "ইউনিয়ন", "union" to "union office", "union" to "civic center",
        "court" to "আদালত", "court" to "কোর্ট", "court" to "কোর্টরুম", "court" to "courtroom", "court" to "court",
        "policestation" to "পুলিশ স্টেশন", "policestation" to "থানা", "policestation" to "police station", "policestation" to "thana",
        "hospital" to "হাসপাতাল", "hospital" to "ক্লিনিক", "hospital" to "ডাক্তারখানা", "hospital" to "hospital", "hospital" to "clinic", "hospital" to "ward",
        "bank" to "ব্যাংক", "bank" to "bank",
        "mosque" to "মসজিদ", "mosque" to "নামাজ", "mosque" to "mosque", "mosque" to "masjid",
        "factory" to "কারখানা", "factory" to "গার্মেন্টস", "factory" to "factory", "factory" to "garment",
        "stage" to "গায়ে হলুদ", "stage" to "অনুষ্ঠান", "stage" to "স্টেজ", "stage" to "বিয়ের আসর", "stage" to "wedding stage", "stage" to "stage",
        "station" to "রেল স্টেশন", "station" to "স্টেশন", "station" to "প্ল্যাটফর্ম", "station" to "train station", "station" to "railway station", "station" to "station",
        "storm" to "কালবৈশাখী", "storm" to "ঝড়", "storm" to "তুফান", "storm" to "storm", "storm" to "tempest",
        "orchard" to "আমবাগান", "orchard" to "বাগান", "orchard" to "orchard", "orchard" to "mango grove", "orchard" to "garden",
        "bamboo" to "বাঁশবাগান", "bamboo" to "bamboo grove", "bamboo" to "bamboo",
        "tea_stall" to "চায়ের দোকান", "tea_stall" to "চায়ের দোকান", "tea_stall" to "চা দোকান", "tea_stall" to "tea stall", "tea_stall" to "tea shop", "tea_stall" to "cafe",
        "super" to "সুপারশপ", "super" to "সুপার মার্কেট", "super" to "supermarket", "super" to "super shop",
        "grocery" to "মুদি দোকান", "grocery" to "মুদির দোকান", "grocery" to "grocery",
        "haat" to "হাটবাজার", "haat" to "হাট", "haat" to "haat",
        "market" to "বাজার", "market" to "মার্কেট", "market" to "market", "market" to "bazaar", "market" to "bazar",
        "shop" to "ফার্মেসি", "shop" to "দোকান", "shop" to "dokan", "shop" to "shop", "shop" to "store", "shop" to "bakery",
        "classroom" to "শ্রেণিকক্ষ", "classroom" to "ক্লাসরুম", "classroom" to "ব্ল্যাকবোর্ড", "classroom" to "classroom", "classroom" to "blackboard",
        "school" to "বিদ্যালয়", "school" to "স্কুল", "school" to "পাঠশালা", "school" to "school", "school" to "campus", "school" to "iskul",
        "pond" to "পুকুর", "pond" to "ডোবা", "pond" to "পুকুরঘাট", "pond" to "pond",
        "river_ghat" to "খেয়া ঘাট", "river_ghat" to "river ghat", "river_ghat" to "kheya",
        "wood_desk" to "wood desk", "wood_desk" to "কাঠের টেবিল", "wood_desk" to "ডেস্ক",
        "interior_blue" to "interior blue", "interior_blue" to "নীল ঘর", "interior_blue" to "somber room",
        "river" to "নদীর ঘাট", "river" to "নদী", "river" to "নদীর", "river" to "ঘাট", "river" to "খাল", "river" to "riverbank", "river" to "river", "river" to "nodi",
        "bridge" to "সেতু", "bridge" to "ব্রিজ", "bridge" to "সাঁকো", "bridge" to "bridge",
        "storeroom" to "আচার বানান", "storeroom" to "স্টোররুম", "storeroom" to "ভান্ডারঘর", "storeroom" to "pantry", "storeroom" to "storeroom",
        "kitchen" to "রান্নাঘর", "kitchen" to "চুলা", "kitchen" to "kitchen",
        "bedroom" to "শোবার ঘর", "bedroom" to "বিছানা", "bedroom" to "মশারি", "bedroom" to "খাট", "bedroom" to "bedroom", "bedroom" to "bedside",
        "living_room" to "বসার ঘর", "living_room" to "ড্রইংরুম", "living_room" to "ড্রইং রুম", "living_room" to "সোফা", "living_room" to "living room", "living_room" to "sofa",
        "veranda" to "বারান্দা", "veranda" to "দাওয়া", "veranda" to "veranda", "veranda" to "porch",
        "motherhouse" to "মায়ের বাড়ি", "motherhouse" to "বাপের বাড়ি", "motherhouse" to "mother's house",
        "roof" to "ছাদ", "roof" to "rooftop", "roof" to "roof",
        "office" to "অফিস", "office" to "মিটিং রুম", "office" to "office",
        "lab" to "ল্যাবরেটরি", "lab" to "ল্যাব", "lab" to "গবেষণাগার", "lab" to "lab", "lab" to "laboratory",
        "library" to "লাইব্রেরি", "library" to "গ্রন্থাগার", "library" to "library",
        "farm" to "খামার", "farm" to "গোয়ালঘর", "farm" to "dairy farm", "farm" to "farm",
        "field" to "ধানক্ষেত", "field" to "ফসলের মাঠ", "field" to "ক্ষেত", "field" to "মাঠ", "field" to "rice field", "field" to "paddy field", "field" to "meadow", "field" to "field",
        "forest" to "জঙ্গল", "forest" to "গহীন বন", "forest" to "forest", "forest" to "jungle", "forest" to "woods",
        "city_street" to "শহরের রাস্তা", "city_street" to "রাজপথ", "city_street" to "রাস্তা", "city_street" to "সড়ক", "city_street" to "শহর", "city_street" to "city street", "city_street" to "street", "city_street" to "city", "city_street" to "avenue",
        "night_road" to "অন্ধকার রাস্তা", "night_road" to "রাতের রাস্তা", "night_road" to "night road", "night_road" to "dark lane", "night_road" to "dark road",
        "courtyard" to "উঠান", "courtyard" to "উঠোন", "courtyard" to "আঙিনা", "courtyard" to "বাড়ি", "courtyard" to "courtyard", "courtyard" to "bari",
        "village" to "গ্রাম", "village" to "পাড়া", "village" to "village", "village" to "gram",
        "home" to "ঘর", "home" to "বাসা", "home" to "ফ্ল্যাট", "home" to "apartment", "home" to "home", "home" to "house"
    )

    private val originMarkers = listOf("থেকে", "ছেড়ে", "বেরিয়ে", "বের হয়ে", "ছাড়ল", "from ", "left ", "leaving ")
    private val destMarkers = listOf("গেল", "গেলাম", "যাই", "যাচ্ছে", "পৌঁছ", "ঢুক", "এসে", "ভেতরে", "সামনে", "to ", "into ", "at ", "in ", "inside ", "arrived ", "reached ", "entered ")

    fun detectBackgroundIdOrNull(placeOrText: String): String? {
        val raw = normalizeMatchText(placeOrText)
        if (raw.isBlank()) return null
        val s = raw.lowercase()
        backgrounds.firstOrNull { it.id.equals(s, true) || normalizeMatchText(it.name).equals(raw, true) }?.let { return it.id }

        // Handle direct HTML ID aliases cleanly
        when (s) {
            "tea" -> return "tea_stall"
            "street", "city" -> return "city_street"
            "night" -> return "night_road"
            "kitchen2" -> return "kitchen"
            "bedroomnight", "dadiroom" -> return "bedroom"
            "hallway" -> return "veranda"
            "living", "flat" -> return "living_room"
        }

        // Specificity + context-aware scoring (no substring collisions; destination beats origin!)
        var bestId: String? = null
        var bestScore = Int.MIN_VALUE
        var bestIdx = Int.MAX_VALUE

        for ((id, kw) in bgKeywords) {
            val idx = findKeywordIndex(raw, s, kw)
            if (idx < 0) continue

            val kwNorm = normalizeMatchText(kw)
            val before = s.substring((idx - 18).coerceAtLeast(0), idx)
            val after = s.substring(idx, (idx + kwNorm.length + 24).coerceAtMost(s.length))

            var score = kwNorm.length * 10
            if (' ' in kwNorm || kwNorm.length >= 7) score += 20
            val isOrigin = originMarkers.any { it in after.take(kwNorm.length + 14) || it in before }
            val isDest = destMarkers.any { it in after || it in before }
            if (isOrigin) score -= 95
            if (isDest && !isOrigin) score += 65

            // Small earliest-index tiebreaker
            val rankScore = score - (idx / 12)
            if (rankScore > bestScore || (rankScore == bestScore && idx < bestIdx)) {
                bestScore = rankScore
                bestIdx = idx
                bestId = id
            }
        }
        return bestId
    }

    fun detectBackgroundId(placeOrText: String, fallback: String = "courtyard"): String =
        detectBackgroundIdOrNull(placeOrText) ?: fallback
}
