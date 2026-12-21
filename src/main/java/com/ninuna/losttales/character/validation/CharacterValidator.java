package com.ninuna.losttales.character.validation;

import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.registry.CharacterArmsRegistry;
import com.ninuna.losttales.character.registry.CharacterChestTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterFactionDefinition;
import com.ninuna.losttales.character.registry.CharacterFactionResolver;
import com.ninuna.losttales.character.registry.CharacterBodyTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.character.registry.CharacterSkinRegistry;
import com.ninuna.losttales.character.server.CharacterCreationRequest;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.chat.profanity.ChatProfanityFilter;
import com.ninuna.losttales.util.LostTalesIdentifiers;
import net.minecraft.entity.player.EntityPlayerMP;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import com.ninuna.losttales.character.lore.LoreCharacterRegistry;

public final class CharacterValidator {

    public static final int MIN_NAME_LENGTH = 2;
    public static final int MAX_NAME_LENGTH = 32;
    public static final int MAX_IDENTIFIER_LENGTH = 64;
    public static final int MIN_AGE = 1;
    public static final int MAX_AGE = 100000;

    private CharacterValidator() {}

    public static CharacterValidationResult validatePlayerCanManage(EntityPlayerMP player) {
        if (player == null || player.worldObj == null) {
            return CharacterValidationResult.failure(CharacterErrorId.INVALID_PLAYER);
        }
        if (player.worldObj.isRemote) {
            return CharacterValidationResult.failure(CharacterErrorId.CLIENT_SIDE_REQUEST);
        }
        if (!player.isEntityAlive()) {
            return CharacterValidationResult.failure(CharacterErrorId.PLAYER_DEAD);
        }
        if (player.isPlayerSleeping()) {
            return CharacterValidationResult.failure(CharacterErrorId.PLAYER_SLEEPING);
        }
        return CharacterValidationResult.success();
    }

    public static CharacterValidationResult validateExpectedRevision(
            CharacterRoster roster, long expectedRevision) {
        if (roster == null) {
            return CharacterValidationResult.failure(CharacterErrorId.INTERNAL_ERROR);
        }
        if (expectedRevision != roster.getRevision()) {
            return CharacterValidationResult.failure(CharacterErrorId.STALE_ROSTER);
        }
        return CharacterValidationResult.success();
    }


    public static CharacterAppearanceValidationResult validateAppearance(
            CharacterRoster roster, UUID exceptCharacterId,
            String requestedName, String requestedRaceId,
            String requestedBodyTypeId, String requestedSkinId,
            String requestedArmsId, String requestedChestTypeId,
            String requestedHistory, int requestedAge) {
        if (roster == null) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INTERNAL_ERROR);
        }

        String normalizedName = normalizeName(requestedName);
        if (normalizedName.length() == 0) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_NAME_EMPTY);
        }
        int nameLength = normalizedName.codePointCount(0, normalizedName.length());
        if (nameLength < MIN_NAME_LENGTH || nameLength > MAX_NAME_LENGTH) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_NAME_LENGTH);
        }
        if (!containsOnlyAllowedNameCharacters(normalizedName)) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_NAME_CHARACTERS);
        }
        if (!CharacterNames.inOneScript(normalizedName)) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_NAME_SCRIPT);
        }
        if (ChatProfanityFilter.hasListedWord(normalizedName,
                ChatProfanityCatalog.effective())) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_NAME_PROFANE);
        }
        if (LoreCharacterRegistry.getByName(normalizedName) != null
                || CharacterNames.isVoice(normalizedName)) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.NAME_RESERVED);
        }
        for (RoleplayCharacter existing : roster.getCharacters()) {
            if (exceptCharacterId != null
                    && exceptCharacterId.equals(existing.getCharacterId())) {
                continue;
            }
            if (CharacterNames.same(normalizedName, existing.getName())) {
                return CharacterAppearanceValidationResult.failure(
                        CharacterErrorId.DUPLICATE_NAME);
            }
        }

        String raceId = LostTalesIdentifiers.normalize(requestedRaceId);
        if (!isValidIdentifierLength(raceId)) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_RACE);
        }
        CharacterRaceDefinition race = CharacterRaceRegistry.get(raceId);
        if (race == null) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_RACE);
        }
        String bodyTypeId = LostTalesIdentifiers.normalize(requestedBodyTypeId);
        if (!isValidIdentifierLength(bodyTypeId)
                || !CharacterBodyTypeRegistry.contains(bodyTypeId)
                || !race.isBodyTypeAllowed(bodyTypeId)) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.INVALID_BODY_TYPE);
        }

        Look look = look(race.getId(), bodyTypeId, requestedSkinId,
                requestedArmsId, requestedChestTypeId);
        if (look.errorId != CharacterErrorId.NONE) {
            return CharacterAppearanceValidationResult.failure(look.errorId);
        }
        String skinId = look.skinId;
        String armsId = look.armsId;
        String chestTypeId = look.chestTypeId;

        String history = normalizeSection(requestedHistory);
        CharacterValidationResult profile = validateProfile(
                CharacterProfile.EMPTY.withSection(
                        CharacterProfile.Section.HISTORY, history),
                requestedAge);
        if (!profile.isValid()) {
            return CharacterAppearanceValidationResult.failure(
                    profile.getErrorId());
        }

        return CharacterAppearanceValidationResult.success(
                new ValidatedCharacterAppearance(normalizedName,
                        race.getId(), bodyTypeId, skinId, armsId, chestTypeId,
                        history, requestedAge));
    }

    public static CharacterAppearanceValidationResult validateLook(
            RoleplayCharacter character, String requestedSkinId,
            String requestedArmsId, String requestedChestTypeId) {
        if (character == null) {
            return CharacterAppearanceValidationResult.failure(
                    CharacterErrorId.CHARACTER_NOT_FOUND);
        }
        Look look = look(character.getRaceId(), character.getBodyTypeId(),
                requestedSkinId, requestedArmsId, requestedChestTypeId);
        if (look.errorId != CharacterErrorId.NONE) {
            return CharacterAppearanceValidationResult.failure(look.errorId);
        }
        return CharacterAppearanceValidationResult.success(
                new ValidatedCharacterAppearance(character.getName(),
                        character.getRaceId(), character.getBodyTypeId(),
                        look.skinId, look.armsId, look.chestTypeId,
                        character.getProfile().section(
                                CharacterProfile.Section.HISTORY),
                        character.getAge()));
    }

    private static final class Look {
        final CharacterErrorId errorId;
        final String skinId;
        final String armsId;
        final String chestTypeId;

        Look(CharacterErrorId errorId, String skinId, String armsId,
             String chestTypeId) {
            this.errorId = errorId;
            this.skinId = skinId;
            this.armsId = armsId;
            this.chestTypeId = chestTypeId;
        }

        static Look refused(CharacterErrorId errorId) {
            return new Look(errorId, "", "", "");
        }
    }

    private static Look look(String raceId, String bodyTypeId,
                             String requestedSkinId,
                             String requestedArmsId,
                             String requestedChestTypeId) {
        String skinId = LostTalesIdentifiers.normalize(requestedSkinId);
        if (!isValidIdentifierLength(skinId)
                || !CharacterSkinRegistry.isCompatible(skinId, raceId, bodyTypeId)) {
            return Look.refused(CharacterErrorId.INVALID_SKIN);
        }
        String armsId = LostTalesIdentifiers.normalize(
                requestedArmsId);
        if (armsId.length() == 0) {
            armsId = CharacterArmsRegistry.defaultFor(bodyTypeId);
        } else if (!isValidIdentifierLength(armsId)
                || !CharacterArmsRegistry.contains(armsId)) {
            return Look.refused(CharacterErrorId.INVALID_ARMS);
        }
        String chestTypeId = LostTalesIdentifiers.normalize(
                requestedChestTypeId);
        if (chestTypeId.length() == 0) {
            chestTypeId = CharacterChestTypeRegistry.defaultFor(bodyTypeId);
        } else if (!isValidIdentifierLength(chestTypeId)
                || !CharacterChestTypeRegistry.contains(chestTypeId)) {
            return Look.refused(CharacterErrorId.INVALID_CHEST_TYPE);
        }
        return new Look(CharacterErrorId.NONE, skinId, armsId, chestTypeId);
    }

    public static CharacterCreationValidationResult validateCreation(
            CharacterRoster roster, CharacterCreationRequest request,
            CharacterFactionResolver factionResolver) {
        if (roster == null || request == null || factionResolver == null) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.INTERNAL_ERROR);
        }

        CharacterValidationResult revision = validateExpectedRevision(
                roster, request.getExpectedRosterRevision());
        if (!revision.isValid()) {
            return CharacterCreationValidationResult.failure(revision.getErrorId());
        }

        int slotIndex = request.getSlotIndex();
        if (!CharacterRoster.isValidSlotIndex(slotIndex)) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.INVALID_SLOT);
        }
        if (slotIndex >= roster.getUnlockedSlotCount()) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.SLOT_HIDDEN);
        }
        if (roster.getCharacterAtSlot(slotIndex) != null) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.SLOT_OCCUPIED);
        }
        if (roster.characterCount() >= CharacterRoster.MAX_SLOTS) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.MAX_CHARACTERS);
        }

        CharacterAppearanceValidationResult appearance = validateAppearance(
                roster, null, request.getName(), request.getRaceId(),
                request.getBodyTypeId(), request.getSkinId(),
                request.getArmsId(), request.getChestTypeId(),
                request.getHistory(), request.getAge());
        if (!appearance.isValid()) {
            return CharacterCreationValidationResult.failure(appearance.getErrorId());
        }
        String normalizedName = appearance.getAppearance().getName();
        String bodyTypeId = appearance.getAppearance().getBodyTypeId();
        String skinId = appearance.getAppearance().getSkinId();
        String armsId = appearance.getAppearance().getArmsId();
        String chestTypeId = appearance.getAppearance().getChestTypeId();
        String history = appearance.getAppearance().getHistory();
        int age = appearance.getAppearance().getAge();
        CharacterRaceDefinition race = CharacterRaceRegistry.get(
                appearance.getAppearance().getRaceId());
        if (race.isStandIn()) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.INVALID_RACE);
        }

        String requestedFactionId = normalizeStableIdentifier(request.getStartingFactionId());
        if (!isValidIdentifierLength(requestedFactionId)) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.INVALID_STARTING_FACTION);
        }
        if (!factionResolver.isAvailable()) {
            return CharacterCreationValidationResult.failure(
                    CharacterErrorId.LOTR_INTEGRATION_UNAVAILABLE);
        }
        CharacterFactionDefinition faction = factionResolver.resolve(requestedFactionId);
        if (faction == null) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.INVALID_STARTING_FACTION);
        }
        if (!faction.isPlayable()) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.STARTING_FACTION_UNAVAILABLE);
        }
        boolean unconventional = request.hasUnconventionalSettings();
        if (!unconventional && !race.isCompatibleWith(faction)) {
            return CharacterCreationValidationResult.failure(CharacterErrorId.INCOMPATIBLE_RACE_FACTION);
        }

        String requestedWaypointId = normalizeStableIdentifier(
                request.getStartingWaypointId());
        if (requestedWaypointId.length() > MAX_IDENTIFIER_LENGTH) {
            return CharacterCreationValidationResult.failure(
                    CharacterErrorId.INVALID_STARTING_WAYPOINT);
        }
        String waypointId = factionResolver.resolveStartingWaypointId(
                faction.getId(), requestedWaypointId, unconventional);
        if (waypointId == null || !isValidIdentifierLength(waypointId)) {
            return CharacterCreationValidationResult.failure(
                    CharacterErrorId.STARTING_WAYPOINT_UNAVAILABLE);
        }

        return CharacterCreationValidationResult.success(new ValidatedCharacterCreation(
                slotIndex,
                normalizedName,
                race.getId(),
                bodyTypeId,
                skinId,
                age,
                faction.getId(),
                waypointId,
                unconventional,
                history,
                armsId,
                chestTypeId
        ));
    }

    public static CharacterValidationResult validateProfile(
            CharacterProfile profile, int age) {
        if (profile == null) {
            return CharacterValidationResult.failure(
                    CharacterErrorId.INVALID_PROFILE_TEXT);
        }
        List<String> words = new ArrayList<String>();
        for (CharacterProfile.Section section : CharacterProfile.Section.values()) {
            String text = profile.section(section);
            if (!isValidSection(section, text)) {
                return CharacterValidationResult.failure(
                        CharacterErrorId.INVALID_PROFILE_TEXT);
            }
            words.add(text);
        }
        for (CharacterProfile.Fact fact : CharacterProfile.Fact.values()) {
            String value = profile.fact(fact);
            if (!isValidLine(value, CharacterProfile.MAX_FACT_LENGTH)) {
                return CharacterValidationResult.failure(
                        CharacterErrorId.INVALID_PROFILE_TEXT);
            }
            words.add(value);
        }
        if (profile.glances().size() > CharacterProfile.MAX_GLANCES) {
            return CharacterValidationResult.failure(
                    CharacterErrorId.INVALID_GLANCE);
        }
        for (CharacterProfile.Glance glance : profile.glances()) {
            if (!isValidGlance(glance)) {
                return CharacterValidationResult.failure(
                        CharacterErrorId.INVALID_GLANCE);
            }
            words.add(glance.getTitle());
            words.add(glance.getLine());
        }
        for (String text : words) {
            if (ChatProfanityFilter.hasListedWord(text,
                    ChatProfanityCatalog.effective())) {
                return CharacterValidationResult.failure(
                        CharacterErrorId.INVALID_PROFILE_TEXT_PROFANE);
            }
        }
        if (age < MIN_AGE || age > MAX_AGE) {
            return CharacterValidationResult.failure(CharacterErrorId.INVALID_AGE);
        }
        return CharacterValidationResult.success();
    }

    public static CharacterProfile.Glance normalizeGlance(
            CharacterProfile.Glance glance) {
        return new CharacterProfile.Glance(glance.getEmoji().trim(),
                normalizeLine(glance.getTitle()),
                normalizeLine(glance.getLine()));
    }

    public static boolean isValidGlance(CharacterProfile.Glance glance) {
        return glance != null && ChatEmoji.fromName(glance.getEmoji()) != null
                && glance.getTitle().length() > 0
                && isValidLine(glance.getTitle(),
                        CharacterProfile.MAX_GLANCE_TITLE_LENGTH)
                && isValidLine(glance.getLine(),
                        CharacterProfile.MAX_GLANCE_LINE_LENGTH);
    }

    public static CharacterValidationResult validateCharacterReference(
            CharacterRoster roster, UUID characterId, long expectedRevision) {
        CharacterValidationResult revision = validateExpectedRevision(roster, expectedRevision);
        if (!revision.isValid()) {
            return revision;
        }
        if (characterId == null) {
            return CharacterValidationResult.failure(CharacterErrorId.INVALID_CHARACTER_ID);
        }
        RoleplayCharacter character = roster.getCharacter(characterId);
        if (character == null || !roster.getOwnerId().equals(character.getOwnerId())) {
            return CharacterValidationResult.failure(CharacterErrorId.CHARACTER_NOT_FOUND);
        }
        return CharacterValidationResult.success();
    }

    public static boolean isWellFormedName(String input) {
        String name = normalizeName(input);
        int length = name.codePointCount(0, name.length());
        return length >= MIN_NAME_LENGTH && length <= MAX_NAME_LENGTH
                && containsOnlyAllowedNameCharacters(name)
                && CharacterNames.inOneScript(name);
    }

    public static String normalizeName(String input) {
        return normalizeWhitespace(input);
    }

    public static CharacterProfile normalizeProfile(CharacterProfile profile) {
        if (profile == null) {
            return CharacterProfile.EMPTY;
        }
        CharacterProfile normalized = CharacterProfile.EMPTY;
        for (CharacterProfile.Section section : CharacterProfile.Section.values()) {
            normalized = normalized.withSection(section,
                    normalizeSection(profile.section(section)));
        }
        for (CharacterProfile.Fact fact : CharacterProfile.Fact.values()) {
            normalized = normalized.withFact(fact,
                    normalizeLine(profile.fact(fact)));
        }
        List<CharacterProfile.Glance> glances =
                new ArrayList<CharacterProfile.Glance>();
        for (CharacterProfile.Glance glance : profile.glances()) {
            glances.add(normalizeGlance(glance));
        }
        return normalized.withGlances(glances);
    }

    public static String normalizeLine(String input) {
        return normalizeWhitespace(withoutInvisibleMarks(input));
    }

    public static String normalizeSection(String input) {
        if (input == null) {
            return "";
        }
        String text = withoutInvisibleMarks(input)
                .replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder output = new StringBuilder(text.length());
        boolean gap = false;
        for (String paragraph : text.split("\n", -1)) {
            String folded = normalizeWhitespace(paragraph);
            if (folded.length() == 0) {
                gap = output.length() > 0;
                continue;
            }
            if (output.length() > 0) {
                output.append(gap ? "\n\n" : "\n");
            }
            gap = false;
            output.append(folded);
        }
        return output.toString();
    }

    private static String normalizeWhitespace(String input) {
        if (input == null) {
            return "";
        }
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFC);
        StringBuilder output = new StringBuilder(normalized.length());
        boolean pendingSpace = false;
        for (int offset = 0; offset < normalized.length();) {
            int codePoint = normalized.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (Character.isWhitespace(codePoint)) {
                if (output.length() > 0) {
                    pendingSpace = true;
                }
                continue;
            }
            if (pendingSpace) {
                output.append(' ');
                pendingSpace = false;
            }
            output.appendCodePoint(codePoint);
        }
        return output.toString();
    }

    public static boolean isValidSection(CharacterProfile.Section section,
                                         String value) {
        return isPrintable(value, section.getMaxLength(), true);
    }

    public static boolean isValidLine(String value, int maxLength) {
        return isPrintable(value, maxLength, false);
    }

    private static boolean isPrintable(String value, int maxLength,
                                       boolean paragraphs) {
        if (value == null || value.codePointCount(0, value.length())
                > maxLength) {
            return false;
        }
        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (paragraphs && codePoint == '\n') {
                continue;
            }
            if (codePoint == 0x00A7 || Character.isISOControl(codePoint)
                    || !Character.isDefined(codePoint)
                    || isInvisibleMark(codePoint)) {
                return false;
            }
        }
        return true;
    }

    static boolean isInvisibleMark(int codePoint) {
        return codePoint <= Character.MAX_VALUE
                        && ChatMessageValidator.isDirectionMark((char)codePoint)
                || codePoint >= 0x200B && codePoint <= 0x200F
                || codePoint >= 0x2060 && codePoint <= 0x2064
                || codePoint == 0xFEFF || codePoint == 0x061C;
    }

    private static String withoutInvisibleMarks(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder kept = new StringBuilder(input.length());
        for (int offset = 0; offset < input.length();) {
            int codePoint = input.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (!isInvisibleMark(codePoint)) {
                kept.appendCodePoint(codePoint);
            }
        }
        return kept.toString();
    }

    public static String normalizeStableIdentifier(String input) {
        return input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isValidIdentifierLength(String value) {
        return value != null && value.length() > 0 && value.length() <= MAX_IDENTIFIER_LENGTH;
    }

    // The font draws nothing past U+FFFF and the Hangul fillers are blank, so names can't use them.
    private static boolean containsOnlyAllowedNameCharacters(String value) {
        boolean containsLetter = false;
        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (codePoint > Character.MAX_VALUE || isBlankLetter(codePoint)) {
                return false;
            }
            if (Character.isLetter(codePoint)) {
                containsLetter = true;
                continue;
            }
            if (Character.isDigit(codePoint) || codePoint == ' '
                    || codePoint == '-' || codePoint == '\'' || codePoint == 0x2019) {
                continue;
            }
            return false;
        }
        return containsLetter;
    }

    private static boolean isBlankLetter(int codePoint) {
        return codePoint == 0x115F || codePoint == 0x1160
                || codePoint == 0x3164 || codePoint == 0xFFA0;
    }
}
