package com.ninuna.losttales.character.registry;

import com.ninuna.losttales.util.LostTalesIdentifiers;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CharacterSkinRegistry {

    public static final String LOTR_TEXTURE_ROOT = CharacterRaceFiles.LOTR_TEXTURES;
    public static final String BUNDLED_TEXTURE_ROOT = CharacterRaceFiles.OWN_TEXTURES;
    // Each client fetches the account skin itself. The placeholder below is never loaded.
    public static final String ACCOUNT_SKIN_ID = "losttales:account_skin";
    public static final String ACCOUNT_SKIN_GROUP = "account";
    private static final String ACCOUNT_TEXTURE_PLACEHOLDER = "losttales:account_skin";
    private static final String OWN_NAMESPACE = "losttales";

    private static volatile Catalog catalog;

    private CharacterSkinRegistry() {}

    public static CharacterSkinDefinition get(String id) {
        return id == null ? null : current().byId.get(LostTalesIdentifiers.normalize(id));
    }

    public static List<CharacterSkinDefinition> getCompatibleSkins(
            String raceId, String bodyTypeId) {
        String skinRace = skinRaceOf(raceId);
        List<CharacterSkinDefinition> raceSkins = current().byRace.get(skinRace);
        if (raceSkins == null || raceSkins.isEmpty()) {
            return Collections.emptyList();
        }
        ArrayList<CharacterSkinDefinition> compatible =
                new ArrayList<CharacterSkinDefinition>();
        for (CharacterSkinDefinition definition : raceSkins) {
            if (definition.isCompatibleWith(skinRace, bodyTypeId)) {
                compatible.add(definition);
            }
        }
        return Collections.unmodifiableList(compatible);
    }

    public static boolean isCompatible(String skinId, String raceId, String bodyTypeId) {
        CharacterSkinDefinition definition = get(skinId);
        return definition != null && definition.isCompatibleWith(skinRaceOf(raceId), bodyTypeId);
    }

    public static String getDefaultSkinId(String raceId, String bodyTypeId, UUID seed) {
        ArrayList<CharacterSkinDefinition> skins = new ArrayList<CharacterSkinDefinition>();
        for (CharacterSkinDefinition definition : getCompatibleSkins(raceId, bodyTypeId)) {
            if (!definition.isAccountSkin()) {
                skins.add(definition);
            }
        }
        if (skins.isEmpty()) {
            return "";
        }
        int hash = seed == null ? 0 : seed.hashCode();
        int index = (hash & Integer.MAX_VALUE) % skins.size();
        return skins.get(index).getId();
    }

    public static List<String> clashes(Collection<CharacterRaceDefinition> races) {
        List<String> clashing = new ArrayList<String>();
        Map<String, CharacterSkinDefinition> byId =
                new LinkedHashMap<String, CharacterSkinDefinition>();
        for (CharacterRaceDefinition race : races) {
            List<CharacterSkinDefinition> skins = skinsOf(race);
            boolean clash = false;
            for (CharacterSkinDefinition skin : skins) {
                if (byId.containsKey(skin.getId())) {
                    clash = true;
                }
            }
            if (clash) {
                clashing.add(race.getId());
                continue;
            }
            for (CharacterSkinDefinition skin : skins) {
                byId.put(skin.getId(), skin);
            }
        }
        return clashing;
    }

    public static String accountSkinIdOf(String raceId) {
        if (CharacterRaceRegistry.HUMAN.equals(raceId)) {
            return ACCOUNT_SKIN_ID;
        }
        int colon = raceId.indexOf(':');
        String namespace = colon < 0 ? OWN_NAMESPACE : raceId.substring(0, colon);
        String path = colon < 0 ? raceId : raceId.substring(colon + 1);
        return ACCOUNT_SKIN_ID + "_" + (OWN_NAMESPACE.equals(namespace)
                ? path : namespace + "_" + path);
    }

    private static String skinRaceOf(String raceId) {
        String canonical = LostTalesIdentifiers.normalize(raceId);
        CharacterRaceDefinition race = CharacterRaceRegistry.get(canonical);
        return race != null && race.isStandIn() ? race.getStandInFor() : canonical;
    }

    private static Catalog current() {
        Catalog known = catalog;
        int revision = CharacterRaceRegistry.revision();
        if (known == null || known.revision != revision) {
            known = new Catalog(revision, CharacterRaceRegistry.getAll());
            catalog = known;
        }
        return known;
    }

    static List<CharacterSkinDefinition> skinsOf(CharacterRaceDefinition race) {
        List<CharacterSkinDefinition> skins = new ArrayList<CharacterSkinDefinition>();
        if (race.isStandIn()) {
            return skins;
        }
        CharacterBody body = race.getBody();
        skins.add(new CharacterSkinDefinition(accountSkinIdOf(race.getId()), race.getId(), "",
                ACCOUNT_SKIN_GROUP, "", 0, ACCOUNT_TEXTURE_PLACEHOLDER,
                body.getAccountSkinModelId(), CharacterSkinLayout.MINECRAFT_64X64, true));
        CharacterBodyModelDefinition model = CharacterBodyModelRegistry.get(body.getModelId());
        int colon = race.getId().indexOf(':');
        String namespace = colon < 0 ? OWN_NAMESPACE : race.getId().substring(0, colon);
        for (CharacterRaceSkins entry : race.getSkins()) {
            String bodyType = entry.getBodyTypeId();
            String bodyTypeSuffix = bodyType.length() == 0 ? "" : "_" + pathOf(bodyType);
            for (int index = 0; index < entry.getCount(); index++) {
                skins.add(new CharacterSkinDefinition(
                        namespace + ":" + entry.getGroup() + bodyTypeSuffix + "_" + index,
                        race.getId(), bodyType, entry.getGroup(), entry.getName(), index,
                        entry.getTexture() + "/" + index + ".png", body.getModelId(),
                        model.getLayout(), false));
            }
        }
        return skins;
    }

    private static String pathOf(String identifier) {
        int colon = identifier.indexOf(':');
        return colon < 0 ? identifier : identifier.substring(colon + 1);
    }

    private static final class Catalog {
        private final int revision;
        private final Map<String, CharacterSkinDefinition> byId;
        private final Map<String, List<CharacterSkinDefinition>> byRace;

        private Catalog(int revision, Collection<CharacterRaceDefinition> races) {
            this.revision = revision;
            LinkedHashMap<String, CharacterSkinDefinition> ids =
                    new LinkedHashMap<String, CharacterSkinDefinition>();
            LinkedHashMap<String, List<CharacterSkinDefinition>> raceSkins =
                    new LinkedHashMap<String, List<CharacterSkinDefinition>>();
            for (CharacterRaceDefinition race : races) {
                List<CharacterSkinDefinition> own = new ArrayList<CharacterSkinDefinition>();
                for (CharacterSkinDefinition skin : skinsOf(race)) {
                    if (!ids.containsKey(skin.getId())) {
                        ids.put(skin.getId(), skin);
                        own.add(skin);
                    }
                }
                raceSkins.put(race.getId(), Collections.unmodifiableList(own));
            }
            this.byId = Collections.unmodifiableMap(ids);
            this.byRace = Collections.unmodifiableMap(raceSkins);
        }
    }
}
