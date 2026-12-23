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

    private val castKeywords: List<Pair<String, String>> = listOf(
        "shashuri" to "শাশুড়ি", "shashuri" to "shashuri",
        "nazma" to "নাজমা", "nazma" to "nazma",
        "selim" to "সেলিম", "selim" to "selim",
        "chachi" to "চাচি", "chachi" to "chachi", "chachi" to "aunt",
        "jamai" to "জামাই", "jamai" to "jamai",
        "bou" to "বউ", "bou" to "bride",
        "agri" to "কৃষি কর্মকর্তা", "agri" to "agri",
        "judge" to "বিচারক", "judge" to "জজ", "judge" to "judge", "judge" to "magistrate",
        "lawyer" to "আইনজীবী", "lawyer" to "উকিল", "lawyer" to "lawyer", "lawyer" to "advocate",
        "police" to "পুলিশ", "police" to "দারোগা", "police" to "ওসি", "police" to "police",
        "officer" to "অফিসার", "officer" to "officer", "officer" to "inspector",
        "delivery" to "ডেলিভারি", "delivery" to "পিওন", "delivery" to "delivery", "delivery" to "courier",
        "doctor" to "ডাক্তার", "doctor" to "চিকিৎসক", "doctor" to "করিম", "doctor" to "doctor", "doctor" to "daktar",
        "nurse" to "নার্স", "nurse" to "সেবিকা", "nurse" to "মায়া", "nurse" to "nurse",
        "teacherf" to "শিক্ষিকা", "teacherf" to "ম্যাডাম", "teacherf" to "মিস", "teacherf" to "clara",
        "teacher" to "শিক্ষক", "teacher" to "স্যার", "teacher" to "মাস্টার", "teacher" to "রহমান", "teacher" to "teacher",
        "shopkeeper" to "দোকানদার", "shopkeeper" to "দোকানী", "shopkeeper" to "তারেক", "shopkeeper" to "shopkeeper", "shopkeeper" to "dokandar",
        "moneylender" to "মহাজন", "moneylender" to "lender",
        "farmer" to "কৃষক", "farmer" to "চাষি", "farmer" to "হামিদ", "farmer" to "farmer", "farmer" to "krishok",
        "scientist" to "বিজ্ঞানী", "scientist" to "গবেষক", "scientist" to "scientist", "scientist" to "nova",
        "chef" to "বাবুর্চি", "chef" to "রাঁধুনি", "chef" to "chef", "chef" to "cook",
        "workerf" to "নারী শ্রমিক", "workerf" to "সহকারী",
        "worker" to "শ্রমিক", "worker" to "মিস্ত্রি", "worker" to "বাবু", "worker" to "worker", "worker" to "builder",
        "imam" to "ইমাম", "imam" to "হুজুর", "imam" to "imam",
        "leader" to "চেয়ারম্যান", "leader" to "মেম্বার", "leader" to "নেতা", "leader" to "chairman", "leader" to "leader",
        "rickshaw" to "রিকশাওয়ালা", "rickshaw" to "rickshaw",
        "boatman" to "মাঝি", "boatman" to "boatman",
        "reporter" to "সাংবাদিক", "reporter" to "রিপোর্টার", "reporter" to "reporter", "reporter" to "aria",
        "rafi" to "রাফি", "rafi" to "রফি", "rafi" to "rafi",
        "mina" to "মিনা", "mina" to "মীনা", "mina" to "mina", "mina" to "meena",
        "sumon" to "সুমন", "sumon" to "sumon",
        "grandma" to "দাদি", "grandma" to "দাদী", "grandma" to "নানি", "grandma" to "নানী", "grandma" to "grandma", "grandma" to "dadi", "grandma" to "nani",
        "grandpa" to "শ্বশুর", "grandpa" to "দাদা", "grandpa" to "নানা", "grandpa" to "মুরুব্বি", "grandpa" to "grandpa", "grandpa" to "dada", "grandpa" to "nana",
        "mother" to "আম্মু", "mother" to "আম্মা", "mother" to "জননী", "mother" to "মা", "mother" to "mom", "mother" to "mother", "mother" to "ammu", "mother" to "amma",
        "father" to "বাবা", "father" to "আব্বু", "father" to "আব্বা", "father" to "পিতা", "father" to "dad", "father" to "father", "father" to "papa", "father" to "baba",
        "student_girl" to "ছাত্রী", "student_girl" to "নাদিয়া", "student_girl" to "নাদিয়া", "student_girl" to "nadia", "student_girl" to "shali", "student_girl" to "শ্যালিকা",
        "student_boy" to "ছাত্র", "student_boy" to "লিও", "student_boy" to "student", "student_boy" to "shala", "student_boy" to "শ্যালক",
        "kid_girl" to "খুকি", "kid_girl" to "মেয়ে", "kid_girl" to "মেয়ে", "kid_girl" to "বোন", "kid_girl" to "girl", "kid_girl" to "lily",
        "kid_boy" to "খোকা", "kid_boy" to "বালক", "kid_boy" to "শিশু", "kid_boy" to "বাচ্চা", "kid_boy" to "ছেলে", "kid_boy" to "boy", "kid_boy" to "kid", "kid_boy" to "toby"
    )

    fun findCharacterByNameOrId(query: String?): CharacterRig {
        val raw = query?.trim().orEmpty()
        val q = raw.lowercase()
        if (q.isBlank()) return characters.first()
        characters.firstOrNull { it.id.equals(q, true) || it.name.equals(q, true) }?.let { return it }

        val tokens = q.split(Regex("[\\s,.:;!?|()\\[\\]\\-]+")).filter { it.isNotBlank() }.toSet()

        // Match earliest keyword in text (respecting word boundary for short Bangla "মা")
        var bestId: String? = null
        var bestIdx = Int.MAX_VALUE
        for ((id, kw) in castKeywords) {
            if (kw == "মা") {
                val m = Regex("(^|[\\s,.:;!?।])মা([\\s,.:;!?।ের]|$)").find(raw)
                if (m != null && m.range.first < bestIdx) {
                    bestIdx = m.range.first
                    bestId = id
                }
            } else {
                val isAsciiWord = kw.all { it in 'a'..'z' } && kw.length <= 4
                val idx = if (isAsciiWord) {
                    if (kw in tokens) q.indexOf(kw) else -1
                } else {
                    val i1 = raw.indexOf(kw)
                    val i2 = q.indexOf(kw)
                    when {
                        i1 >= 0 && i2 >= 0 -> minOf(i1, i2)
                        i1 >= 0 -> i1
                        else -> i2
                    }
                }
                if (idx >= 0 && idx < bestIdx) {
                    bestIdx = idx
                    bestId = id
                }
            }
        }
        return characters.firstOrNull { it.id == bestId } ?: characters.first()
    }

    fun findAllCharactersInText(text: String, excludeIds: Set<String> = emptySet(), limit: Int = 4): List<CharacterRig> {
        val q = text.lowercase()
        val tokens = q.split(Regex("[\\s,.:;!?|()\\[\\]\\-]+")).filter { it.isNotBlank() }.toSet()
        val hits = mutableListOf<Pair<Int, String>>()
        for ((id, kw) in castKeywords) {
            if (id in excludeIds) continue
            val idx = if (kw == "মা") {
                Regex("(^|[\\s,.:;!?।])মা([\\s,.:;!?।ের]|$)").find(text)?.range?.first ?: -1
            } else if (kw.all { it in 'a'..'z' } && kw.length <= 4) {
                if (kw in tokens) q.indexOf(kw) else -1
            } else {
                val i = text.indexOf(kw, ignoreCase = true)
                i
            }
            if (idx >= 0) hits.add(idx to id)
        }
        return hits.sortedBy { it.first }
            .map { it.second }
            .distinct()
            .take(limit)
            .mapNotNull { id -> characters.firstOrNull { it.id == id } }
    }

    /**
     * Ported from HTML `BGKEY` + `MX2_BGKEY` + `detectBg(t)`:
     * Matches earliest-appearing keyword first across English, Bangla, and Banglish!
     */
    private val bgKeywords: List<Pair<String, String>> = listOf(
        // Specific civic / interior / outdoor cues (Bangla + English + Banglish)
        "agrioffice" to "কৃষি অফিস", "agrioffice" to "advisory office", "agrioffice" to "agri office",
        "union" to "ইউনিয়ন", "union" to "union office", "union" to "civic center",
        "court" to "আদালত", "court" to "কোর্ট", "court" to "courtroom", "court" to "court",
        "policestation" to "থানা", "policestation" to "police station", "policestation" to "thana",
        "hospital" to "হাসপাতাল", "hospital" to "ক্লিনিক", "hospital" to "ডাক্তারখানা", "hospital" to "hospital", "hospital" to "clinic", "hospital" to "doctor",
        "bank" to "ব্যাংক", "bank" to "bank",
        "mosque" to "মসজিদ", "mosque" to "নামাজ", "mosque" to "mosque", "mosque" to "masjid",
        "factory" to "কারখানা", "factory" to "গার্মেন্টস", "factory" to "factory", "factory" to "mill",
        "stage" to "গায়ে হলুদ", "stage" to "অনুষ্ঠান", "stage" to "স্টেজ", "stage" to "বিয়ে", "stage" to "wedding", "stage" to "stage",
        "station" to "স্টেশন", "station" to "রেল", "station" to "ট্রেন", "station" to "station", "station" to "train",
        "storm" to "ঝড়", "storm" to "তুফান", "storm" to "storm", "storm" to "tempest",
        "orchard" to "আমবাগান", "orchard" to "বাগান", "orchard" to "orchard", "orchard" to "mango", "orchard" to "garden",
        "bamboo" to "বাঁশবাগান", "bamboo" to "বাঁশ", "bamboo" to "bamboo",
        "tea_stall" to "চায়ের দোকান", "tea_stall" to "চায়ের", "tea_stall" to "চা দোকান", "tea_stall" to "চা খে", "tea_stall" to "tea stall", "tea_stall" to "cafe",
        "super" to "সুপারশপ", "super" to "সুপার মার্কেট", "super" to "supermarket", "super" to "mart",
        "grocery" to "মুদি দোকান", "grocery" to "মুদি", "grocery" to "grocery",
        "haat" to "হাট", "haat" to "haat",
        "market" to "বাজার", "market" to "মার্কেট", "market" to "market", "market" to "bazaar", "market" to "bazar",
        "shop" to "ফার্মেসি", "shop" to "দোকান", "shop" to "dokan", "shop" to "shop", "shop" to "store", "shop" to "ledger",
        "classroom" to "শ্রেণিকক্ষ", "classroom" to "ক্লাস", "classroom" to "ব্ল্যাকবোর্ড", "classroom" to "classroom", "classroom" to "study", "classroom" to "blackboard",
        "school" to "স্কুল", "school" to "বিদ্যালয়", "school" to "বিদ্যালয়", "school" to "পাঠশালা", "school" to "school", "school" to "campus", "school" to "iskul",
        "pond" to "পুকুর", "pond" to "ডোবা", "pond" to "কচুরিপানা", "pond" to "pond",
        "river" to "নদী", "river" to "নদীর", "river" to "ঘাট", "river" to "খাল", "river" to "নৌকা", "river" to "river", "river" to "riverbank", "river" to "boat", "river" to "nodi",
        "bridge" to "সেতু", "bridge" to "ব্রিজ", "bridge" to "সাঁকো", "bridge" to "bridge",
        "storeroom" to "আচার বানান", "storeroom" to "স্টোর", "storeroom" to "বয়াম", "storeroom" to "pantry", "storeroom" to "storeroom",
        "kitchen" to "রান্নাঘর", "kitchen" to "চুলা", "kitchen" to "রান্না", "kitchen" to "kitchen", "kitchen" to "cook",
        "bedroom" to "শোবার ঘর", "bedroom" to "বিছানা", "bedroom" to "মশারি", "bedroom" to "খাট", "bedroom" to "bedroom", "bedroom" to "suitcase", "bedroom" to "sleep",
        "living_room" to "বসার ঘর", "living_room" to "ড্রইং", "living_room" to "সোফা", "living_room" to "living room", "living_room" to "sofa",
        "veranda" to "বারান্দা", "veranda" to "দাওয়া", "veranda" to "veranda", "veranda" to "porch",
        "motherhouse" to "মায়ের বাড়ি", "motherhouse" to "মায়ের বাড়ি", "motherhouse" to "mother's house",
        "roof" to "ছাদ", "roof" to "rooftop", "roof" to "roof",
        "office" to "অফিস", "office" to "মিটিং", "office" to "office", "office" to "desk",
        "lab" to "ল্যাব", "lab" to "গবেষণা", "lab" to "বিজ্ঞান", "lab" to "lab", "lab" to "experiment",
        "library" to "লাইব্রেরি", "library" to "গ্রন্থাগার", "library" to "library",
        "farm" to "খামার", "farm" to "গোয়াল", "farm" to "দুধ", "farm" to "farm", "farm" to "dairy",
        "field" to "ধানক্ষেত", "field" to "ক্ষেত", "field" to "মাঠ", "field" to "ফসল", "field" to "wheat", "field" to "rice field", "field" to "meadow",
        "forest" to "জঙ্গল", "forest" to "বন", "forest" to "forest", "forest" to "jungle", "forest" to "woods",
        "city_street" to "শহরের রাস্তা", "city_street" to "রাস্তা", "city_street" to "সড়ক", "city_street" to "শহর", "city_street" to "street", "city_street" to "city", "city_street" to "avenue",
        "night_road" to "মধ্যরাত", "night_road" to "অন্ধকার", "night_road" to "গভীর রাত", "night_road" to "midnight", "night_road" to "night road", "night_road" to "dark lane",
        "courtyard" to "উঠান", "courtyard" to "আঙিনা", "courtyard" to "বাড়ি", "courtyard" to "বাড়ি", "courtyard" to "courtyard", "courtyard" to "bari",
        "home" to "ঘর", "home" to "বাসা", "home" to "ফ্ল্যাট", "home" to "home", "home" to "house"
    )

    fun detectBackgroundIdOrNull(placeOrText: String): String? {
        val raw = placeOrText.trim()
        if (raw.isBlank()) return null
        val s = raw.lowercase()
        backgrounds.firstOrNull { it.id.equals(s, true) || it.name.equals(s, true) }?.let { return it.id }

        // Handle short HTML ID aliases directly
        when (s) {
            "tea" -> return "tea_stall"
            "street", "city" -> return "city_street"
            "night" -> return "night_road"
            "kitchen2" -> return "kitchen"
            "bedroomnight", "dadiroom" -> return "bedroom"
            "hallway" -> return "veranda"
            "living", "flat" -> return "living_room"
        }

        // Earliest index wins (mirroring HTML `detectBg` & `MX2_BGKEY` behavior)
        var bestId: String? = null
        var bestIdx = Int.MAX_VALUE
        for ((id, kw) in bgKeywords) {
            val idx = raw.indexOf(kw, ignoreCase = true)
            if (idx in 0 until bestIdx) {
                bestIdx = idx
                bestId = id
            }
        }
        if (bestId != null) return bestId

        if ("গ্রাম" in raw || "পাড়া" in raw || "village" in s || "gram" in s) return "village"
        if ("রাত" in raw || "night" in s || "raat" in s) return "night_road"
        return null
    }

    fun detectBackgroundId(placeOrText: String, fallback: String = "courtyard"): String =
        detectBackgroundIdOrNull(placeOrText) ?: fallback
}
