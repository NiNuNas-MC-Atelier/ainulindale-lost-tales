package com.ninuna.losttales.client.settings;

import com.ninuna.losttales.client.camera.CameraPresetDefinition;
import com.ninuna.losttales.client.camera.CameraPresetFileStore;
import com.ninuna.losttales.client.camera.ThirdPersonCameraRuntime;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.config.LostTalesConfigWords;
import com.ninuna.losttales.config.client.LostTalesThirdPersonConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class ClientSettingsSections {
    private static final String PREFIX = "gui.losttales.settings.";

    public static final Settings.Sections SECTIONS = new Settings.Sections() {
        @Override
        public void addTo(Settings settings) {
            settings.addSection(Settings.Place.HUD, hud());
            settings.addSection(Settings.Place.HUD, compass());
            settings.addSection(Settings.Place.QUESTS, quests());
            settings.addSection(Settings.Place.MAP, map());
            settings.addSection(Settings.Place.CLIENT, camera());
            settings.addSection(Settings.Place.MOTION, motion());
            settings.addSection(Settings.Place.CLIENT, screens());
            settings.addSection(Settings.Place.CLIENT, appearance());
            settings.addSection(Settings.Place.CLIENT, developer());
        }
    };

    private ClientSettingsSections() {}

    public static void install() {
        Settings.addSections(SECTIONS);
    }

    enum OptionFile {
        CLIENT(LostTalesConfig.class, Settings.Store.CLIENT_FILE,
                LostTalesConfig.CATEGORY_CLIENT) {
            @Override
            String shipped(String key) {
                return LostTalesConfig.shippedClientValue(key);
            }

            @Override
            double[] bounds(String key) {
                return LostTalesConfig.shippedClientBounds(key);
            }
        },
        CAMERA(LostTalesThirdPersonConfig.class, Settings.Store.CAMERA_FILE,
                LostTalesThirdPersonConfig.CATEGORY_CAMERA) {
            @Override
            String shipped(String key) {
                return LostTalesThirdPersonConfig.shippedValue(key);
            }

            @Override
            double[] bounds(String key) {
                return LostTalesThirdPersonConfig.shippedBounds(key);
            }
        };

        final Class<?> owner;
        final Settings.Store store;
        final String category;

        OptionFile(Class<?> owner, Settings.Store store, String category) {
            this.owner = owner;
            this.store = store;
            this.category = category;
        }

        String nameKey(String key) {
            return LostTalesConfigWords.nameKey(this.category, key);
        }

        abstract String shipped(String key);

        abstract double[] bounds(String key);
    }

    private abstract static class OptionSection extends Settings.GroupedSection {
        private final String id;

        OptionSection(String id) {
            this.id = id;
        }

        @Override
        public String titleKey() {
            return PREFIX + "section." + this.id;
        }
    }

    private static Settings.Section hud() {
        return new OptionSection("hud") {
            {
                panel("compass", "compass", "Compass");
                panel("fellowship", "fellowship", "Fellowship");
                panel("quick_loot", "quick_loot", "QuickLoot");
                add(number(OptionFile.CLIENT, "quickLootHudMaxRows", 1.0D, 0));
                panel("quest", "quest", "QuestTracker");
                panel("notifications", "notifications", "notification");
            }

            private void panel(String group, String element, String name) {
                group(PREFIX + "hud.group." + group);
                String field = Character.toLowerCase(name.charAt(0))
                        + name.substring(1);
                add(offset(element, field + "HudOffsetX", field + "HudOffsetY",
                        true));
                add(offset(element, field + "HudOffsetY", field + "HudOffsetX",
                        false));
            }
        };
    }

    private static Settings.Setting offset(final String element, String key,
                                           String otherKey,
                                           final boolean across) {
        final OptionField axis = OptionField.find(LostTalesConfig.class, key,
                double.class);
        final OptionField other = OptionField.find(LostTalesConfig.class,
                otherKey, double.class);
        if (axis == null || other == null) {
            return null;
        }
        return new Settings.Numeric(key, PREFIX
                + (across ? "hud.panel.across" : "hud.panel.down"), 1.0D, 1) {
            @Override
            protected double get() {
                return axis.getNumber();
            }

            @Override
            protected void set(double value) {
                LostTalesConfig.updateHudOffset(element,
                        across ? value : other.getNumber(),
                        across ? other.getNumber() : value);
            }

            @Override
            protected double shippedNumber() {
                double[] place = LostTalesConfig.defaultHudOffset(element);
                return place == null ? Double.NaN : place[across ? 0 : 1];
            }
        };
    }

    private static Settings.Section compass() {
        return new OptionSection("compass") {
            {
                add(number(OptionFile.CLIENT, "compassHudDisplayRadius", 5.0D, 0));
                add(toggle(OptionFile.CLIENT, "showStaticCompassMarkers"));
                add(toggle(OptionFile.CLIENT, "showLotrWaypointCompassMarkers"));
                add(toggle(OptionFile.CLIENT, "showHostileCompassMarkers"));
                add(number(OptionFile.CLIENT, "hostileCompassMarkerScanRadius", 1.0D, 0));
                add(number(OptionFile.CLIENT, "fellowshipCompassMarkerFadeRadius", 10.0D, 0));
            }
        };
    }

    private static Settings.Section quests() {
        return new OptionSection("quests") {
            {
                add(number(OptionFile.CLIENT, "questTrackerMaxQuests", 1.0D, 0));
                add(number(OptionFile.CLIENT, "questTrackerObjectiveLineCount", 1.0D, 0));
                add(toggle(OptionFile.CLIENT, "showQuestBanners"));
                add(toggle(OptionFile.CLIENT, "showNativeLotrQuestTracker"));
                add(toggle(OptionFile.CLIENT, "enableQuestConversation"));
                add(toggle(OptionFile.CLIENT, "showQuestChatFeedback"));
                add(toggle(OptionFile.CLIENT, "playQuestSounds"));
                group(PREFIX + "quests.group.world");
                add(toggle(OptionFile.CLIENT, "showWorldLabels"));
                add(toggle(OptionFile.CLIENT, "showDiscoveredWorldMapMarkers"));
                add(number(OptionFile.CLIENT, "worldQuestMarkerMaxDistance", 8.0D, 0));
            }
        };
    }

    private static Settings.Section map() {
        return new OptionSection("map") {
            {
                add(toggle(OptionFile.CLIENT, "showHostileMapMarkers"));
                add(number(OptionFile.CLIENT, "hostileMapMarkerDisplayRadius", 1.0D, 0));
                group(PREFIX + "map.group.terrain");
                add(new Settings.Numeric("closeMapTerrainTransitionStartZoom",
                        OptionFile.CLIENT.nameKey(
                                "closeMapTerrainTransitionStartZoom"), 0.05D, 2) {
                    @Override
                    protected double get() {
                        return LostTalesConfig.closeMapTerrainTransitionStartZoom;
                    }

                    @Override
                    protected void set(double value) {
                        LostTalesConfig.closeMapTerrainTransitionStartZoom = value;
                        keepTerrainFadeInOrder();
                    }
                });
                add(new Settings.Numeric("closeMapTerrainTransitionEndZoom",
                        OptionFile.CLIENT.nameKey(
                                "closeMapTerrainTransitionEndZoom"), 0.05D, 2) {
                    @Override
                    protected double get() {
                        return LostTalesConfig.closeMapTerrainTransitionEndZoom;
                    }

                    @Override
                    protected void set(double value) {
                        LostTalesConfig.closeMapTerrainTransitionEndZoom = value;
                        keepTerrainFadeInOrder();
                    }
                });
            }
        };
    }

    private static void keepTerrainFadeInOrder() {
        if (LostTalesConfig.closeMapTerrainTransitionEndZoom
                > LostTalesConfig.closeMapTerrainTransitionStartZoom) {
            return;
        }
        double[] bounds = LostTalesConfig.shippedClientBounds(
                "closeMapTerrainTransitionEndZoom");
        double highest = bounds == null ? Double.MAX_VALUE : bounds[1];
        LostTalesConfig.closeMapTerrainTransitionEndZoom = Math.min(highest,
                LostTalesConfig.closeMapTerrainTransitionStartZoom + 0.05D);
    }

    private static Settings.Section camera() {
        return new OptionSection("camera") {
            {
                add(new Settings.ModSwitch("enabled",
                        OptionFile.CAMERA.nameKey("enabled")) {
                    @Override
                    protected boolean get() {
                        return LostTalesThirdPersonConfig.enabled;
                    }

                    @Override
                    protected void set(boolean on) {
                        LostTalesThirdPersonConfig.enabled = on;
                    }

                    @Override
                    protected String shipped() {
                        return shippedOf(OptionFile.CAMERA, this.key);
                    }

                    @Override
                    public Settings.Store store() {
                        return Settings.Store.CAMERA_FILE;
                    }

                    @Override
                    public void changed() {
                        ThirdPersonCameraRuntime.resetSession();
                    }
                });
                add(new CameraPreset());
                add(toggle(OptionFile.CAMERA, "enableFovEffects"));
                add(toggle(OptionFile.CAMERA, "defaultRightShoulder"));

                group(PREFIX + "camera.group.framing");
                add(number(OptionFile.CAMERA, "distanceMultiplier", 0.05D, 2));
                add(new CameraNumber("minimumZoomDistance", 0.05D, 2) {
                    @Override
                    protected double get() {
                        return LostTalesThirdPersonConfig.minimumZoomDistance;
                    }

                    @Override
                    protected void set(double value) {
                        LostTalesThirdPersonConfig.minimumZoomDistance = value;
                        LostTalesThirdPersonConfig.maximumZoomDistance = Math.max(
                                LostTalesThirdPersonConfig.maximumZoomDistance,
                                value);
                    }
                });
                add(new CameraNumber("maximumZoomDistance", 0.25D, 2) {
                    @Override
                    protected double get() {
                        return LostTalesThirdPersonConfig.maximumZoomDistance;
                    }

                    @Override
                    protected void set(double value) {
                        LostTalesThirdPersonConfig.maximumZoomDistance = Math.max(
                                value,
                                LostTalesThirdPersonConfig.minimumZoomDistance);
                    }
                });
                add(number(OptionFile.CAMERA, "zoomStep", 0.05D, 2));
                add(number(OptionFile.CAMERA, "shoulderOffsetMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "verticalOffsetMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "transitionSpeedMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "collisionPadding", 0.01D, 2));
                add(number(OptionFile.CAMERA, "collisionReleaseRate", 0.5D, 1));

                group(PREFIX + "camera.group.aiming");
                add(toggle(OptionFile.CAMERA, "enableTargetCrosshair"));
                add(toggle(OptionFile.CAMERA, "enableCameraIntentTargeting"));

                group(PREFIX + "camera.group.lock");
                add(toggle(OptionFile.CAMERA, "enableTargetLock"));
                add(toggle(OptionFile.CAMERA, "enableTargetLockIndicator"));
                add(new CameraNumber("targetLockSelectionRange", 1.0D, 0) {
                    @Override
                    protected double get() {
                        return LostTalesThirdPersonConfig.targetLockSelectionRange;
                    }

                    @Override
                    protected void set(double value) {
                        LostTalesThirdPersonConfig.targetLockSelectionRange = value;
                        LostTalesThirdPersonConfig.targetLockReleaseRange = Math.max(
                                LostTalesThirdPersonConfig.targetLockReleaseRange,
                                value);
                    }
                });
                add(new CameraNumber("targetLockReleaseRange", 1.0D, 0) {
                    @Override
                    protected double get() {
                        return LostTalesThirdPersonConfig.targetLockReleaseRange;
                    }

                    @Override
                    protected void set(double value) {
                        LostTalesThirdPersonConfig.targetLockReleaseRange = Math.max(
                                value,
                                LostTalesThirdPersonConfig.targetLockSelectionRange);
                    }
                });
                add(number(OptionFile.CAMERA, "targetLockSelectionAngle", 1.0D, 0));
                add(number(OptionFile.CAMERA, "targetLockYawSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "targetLockPitchSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "targetLockHeightFactor", 0.05D, 2));
                add(number(OptionFile.CAMERA,
                        "targetLockLineOfSightGraceSeconds", 0.05D, 2));

                group(PREFIX + "camera.group.projectiles");
                add(toggle(OptionFile.CAMERA, "enableProjectileAimCorrection"));
                add(toggle(OptionFile.CAMERA, "enableProjectilePrediction"));
                add(number(OptionFile.CAMERA, "projectileAimDistance", 4.0D, 0));
                add(number(OptionFile.CAMERA,
                        "projectileTrajectorySamplesPerTick", 1.0D, 0));
                add(number(OptionFile.CAMERA, "projectileTrajectorySmoothing", 0.05D, 2));
                add(number(OptionFile.CAMERA,
                        "projectileTrajectoryOriginBlendDistance", 0.1D, 1));
                add(number(OptionFile.CAMERA, "projectileTrajectoryLineWidth", 0.1D, 1));
                add(number(OptionFile.CAMERA, "projectileTrajectoryOpacity", 0.05D, 2));
                add(toggle(OptionFile.CAMERA, "enableChargeTierFeedback"));
                add(toggle(OptionFile.CAMERA, "enableChargeTierParticles"));
                add(toggle(OptionFile.CAMERA, "enableChargeTierSounds"));

                group(PREFIX + "camera.group.motion");
                add(toggle(OptionFile.CAMERA, "enableCameraMotion"));
                add(number(OptionFile.CAMERA, "cameraMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "airborneMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "landingMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "ridingMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "swimmingMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "attackMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "damageMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "explosionMotionMultiplier", 0.05D, 2));
                add(number(OptionFile.CAMERA, "explosionMotionRadius", 1.0D, 0));

                group(PREFIX + "camera.group.body");
                add(toggle(OptionFile.CAMERA, "enableDirectionalMovement"));
                add(toggle(OptionFile.CAMERA,
                        "enableSwimmingDirectionalMovement"));
                add(number(OptionFile.CAMERA, "bodyRotationSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "sprintBodyRotationSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "aimingBodyRotationSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "attackBodyRotationSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "attackCommitmentSeconds", 0.05D, 2));
                add(toggle(OptionFile.CAMERA, "combatProfileWithWeaponHeld"));
                add(number(OptionFile.CAMERA, "combatProfileHoldSeconds", 0.25D, 2));

                group(PREFIX + "camera.group.head");
                add(number(OptionFile.CAMERA, "headTrackingAngle", 1.0D, 0));
                add(number(OptionFile.CAMERA, "headTrackingSpeed", 10.0D, 0));
                add(number(OptionFile.CAMERA, "headTrackingHysteresisAngle", 0.5D, 1));
                add(number(OptionFile.CAMERA, "headTrackingTransitionSeconds", 0.05D, 2));
            }
        };
    }

    private abstract static class CameraNumber extends Settings.Numeric {
        CameraNumber(String key, double step, int decimals) {
            super(key, OptionFile.CAMERA.nameKey(key), step, decimals);
        }

        @Override
        protected double[] bounds() {
            return OptionFile.CAMERA.bounds(this.key);
        }

        @Override
        protected String shipped() {
            return shippedOf(OptionFile.CAMERA, this.key);
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.CAMERA_FILE;
        }
    }

    private static final class CameraPreset extends Settings.ModSetting {
        CameraPreset() {
            super("cameraPreset", OptionFile.CAMERA.nameKey("cameraPreset"));
        }

        @Override
        public String value() {
            CameraPresetDefinition definition = CameraPresetFileStore
                    .getDefinition(LostTalesThirdPersonConfig.cameraPreset);
            return definition == null ? LostTalesThirdPersonConfig.cameraPreset
                    : CameraPresetFileStore.displayName(definition);
        }

        @Override
        public List<String> words() {
            List<String> words = new ArrayList<String>();
            for (String preset : CameraPresetFileStore.getConfigValues()) {
                CameraPresetDefinition definition =
                        CameraPresetFileStore.getDefinition(preset);
                words.add(definition == null ? preset
                        : CameraPresetFileStore.displayName(definition));
            }
            return words;
        }

        @Override
        public int wordIndex() {
            return Arrays.asList(CameraPresetFileStore.getConfigValues())
                    .indexOf(LostTalesThirdPersonConfig.cameraPreset);
        }

        @Override
        public int shippedWordIndex() {
            return Arrays.asList(CameraPresetFileStore.getConfigValues())
                    .indexOf(CameraPresetFileStore.normalizeId(shipped()));
        }

        @Override
        public void pickWord(int index) {
            String[] presets = CameraPresetFileStore.getConfigValues();
            if (index >= 0 && index < presets.length) {
                LostTalesThirdPersonConfig.cameraPreset = presets[index];
            }
        }

        @Override
        public void restore() {
            String shipped = CameraPresetFileStore.normalizeId(shipped());
            if (CameraPresetFileStore.getDefinition(shipped) != null) {
                LostTalesThirdPersonConfig.cameraPreset = shipped;
            }
        }

        @Override
        protected String shipped() {
            return shippedOf(OptionFile.CAMERA, this.key);
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.CAMERA_FILE;
        }

        @Override
        public void changed() {
            ThirdPersonCameraRuntime.resetSession();
        }
    }

    private static Settings.Section motion() {
        return new OptionSection("motion") {
            {
                add(toggle(OptionFile.CLIENT, "animations"));
                add(number(OptionFile.CLIENT, "animationSpeed", 0.05D, 2));
                add(toggle(OptionFile.CLIENT, "reducedMotion"));
            }
        };
    }

    private static Settings.Section screens() {
        return new OptionSection("screens") {
            {
                add(toggle(OptionFile.CLIENT, "enableGuiBackground"));
                add(number(OptionFile.CLIENT, "guiBackgroundOpacity", 0.05D, 2));
                add(toggle(OptionFile.CLIENT, "enableGuiBackgroundBlur"));
                add(toggle(OptionFile.CLIENT, "guiAlwaysBlur"));
                add(number(OptionFile.CLIENT, "guiBlurStrength", 0.5D, 1));
            }
        };
    }

    private static Settings.Section appearance() {
        return new OptionSection("appearance") {
            {
                add(toggle(OptionFile.CLIENT, "showSkinOverlays"));
                add(toggle(OptionFile.CLIENT, "chestPhysics"));
                add(number(OptionFile.CLIENT, "chestBounce", 0.05D, 2));
            }
        };
    }

    private static Settings.Section developer() {
        return new OptionSection("developer") {
            {
                add(line(OptionFile.CLIENT, "devSkinOverridePath"));
                add(choice(OptionFile.CLIENT, "devSkinOverrideArms",
                        LostTalesConfig.DEV_SKIN_ARMS, "developer.arms."));
            }
        };
    }

    private static String shippedOf(OptionFile file, String key) {
        String value = file.shipped(key);
        return value == null ? "" : value;
    }

    static Settings.Setting toggle(OptionFile file, String key) {
        return toggle(file, key, file.nameKey(key));
    }

    static Settings.Setting toggle(final OptionFile file, String key,
                                   String labelKey) {
        final OptionField field = OptionField.find(file.owner, key,
                boolean.class);
        if (field == null) {
            return null;
        }
        return new Settings.ModSwitch(key, labelKey) {
            @Override
            protected boolean get() {
                return field.getBoolean();
            }

            @Override
            protected void set(boolean on) {
                field.setBoolean(on);
            }

            @Override
            protected String shipped() {
                return shippedOf(file, this.key);
            }

            @Override
            public Settings.Store store() {
                return file.store;
            }
        };
    }

    static Settings.Setting number(final OptionFile file, String key,
                                   double step, int decimals) {
        final OptionField field = OptionField.find(file.owner, key,
                int.class, float.class, double.class);
        if (field == null) {
            return null;
        }
        return new Settings.Numeric(key, file.nameKey(key), step, decimals) {
            @Override
            protected double get() {
                return field.getNumber();
            }

            @Override
            protected void set(double value) {
                field.setNumber(value);
            }

            @Override
            protected double[] bounds() {
                return file.bounds(this.key);
            }

            @Override
            protected String shipped() {
                return shippedOf(file, this.key);
            }

            @Override
            public Settings.Store store() {
                return file.store;
            }
        };
    }

    static Settings.Setting choice(final OptionFile file, String key,
                                   final String[] words, String wordPrefix) {
        final OptionField field = OptionField.find(file.owner, key,
                String.class);
        if (field == null) {
            return null;
        }
        return new Settings.ModChoice(key, file.nameKey(key), words,
                PREFIX + wordPrefix) {
            @Override
            protected String get() {
                String now = field.getString().trim().toLowerCase(Locale.ROOT);
                for (String word : words) {
                    if (word.equalsIgnoreCase(now)) {
                        return word;
                    }
                }
                return words[0];
            }

            @Override
            protected void set(String word) {
                field.setString(word);
            }

            @Override
            protected String shipped() {
                return shippedOf(file, this.key);
            }

            @Override
            public Settings.Store store() {
                return file.store;
            }
        };
    }

    static Settings.Setting line(final OptionFile file, String key) {
        final OptionField field = OptionField.find(file.owner, key,
                String.class);
        if (field == null) {
            return null;
        }
        return new Settings.Line(key, file.nameKey(key)) {
            @Override
            protected String get() {
                return field.getString();
            }

            @Override
            protected void set(String text) {
                field.setString(text);
            }

            @Override
            protected String shipped() {
                return shippedOf(file, this.key);
            }

            @Override
            public Settings.Store store() {
                return file.store;
            }
        };
    }
}
