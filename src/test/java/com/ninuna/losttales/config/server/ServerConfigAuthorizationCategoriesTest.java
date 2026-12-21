package com.ninuna.losttales.config.server;

import com.ninuna.losttales.config.LostTalesConfig;
import net.minecraftforge.common.config.Configuration;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ServerConfigAuthorizationCategoriesTest {

    @Test
    public void theRolesAndTheChannelGatesAreNotOnTheSettingsSurface() {
        Configuration config = new Configuration();
        config.get(LostTalesConfig.CATEGORY_ROLES, "definitions",
                new String[] {"operator=name:Operator"}).set(
                        new String[] {"operator=name:Operator"});
        config.get(LostTalesConfig.CATEGORY_ROLES, "members",
                new String[0]).set(new String[0]);
        config.get(LostTalesConfig.CATEGORY_ROLES, "permissions",
                new String[0]).set(new String[0]);
        config.get(LostTalesConfig.CATEGORY_CHANNELS, "gates",
                new String[] {"operator=read:operator;send:operator"}).set(
                        new String[] {"operator=read:operator;send:operator"});
        config.get(LostTalesConfig.CATEGORY_CHAT, "proximityRadius", 64).set(64);

        List<ServerConfigEntry> entries = ServerConfigSnapshot.fromConfiguration(
                config, ServerConfigSnapshot.EXCLUDED_CATEGORIES,
                Collections.<String>emptySet(), ServerConfigSnapshot.SECRET_KEYS);

        assertNull("the role definitions are not offered",
                ServerConfigSnapshot.find(entries,
                        LostTalesConfig.CATEGORY_ROLES, "definitions"));
        assertNull("nor who holds them",
                ServerConfigSnapshot.find(entries,
                        LostTalesConfig.CATEGORY_ROLES, "members"));
        assertNull("nor the capabilities they reach",
                ServerConfigSnapshot.find(entries,
                        LostTalesConfig.CATEGORY_ROLES, "permissions"));
        assertNull("nor the gates a channel asks for",
                ServerConfigSnapshot.find(entries,
                        LostTalesConfig.CATEGORY_CHANNELS, "gates"));
        assertEquals("an ordinary server setting still is", 1, entries.size());
        assertEquals(LostTalesConfig.CATEGORY_CHAT, entries.get(0).getCategory());
    }

    @Test
    public void aSubcategoryOfTheRolesIsNotOnTheSettingsSurface() {
        Configuration config = new Configuration();
        config.get(LostTalesConfig.CATEGORY_ROLES + Configuration.CATEGORY_SPLITTER + "extra",
                "grants", new String[0]).set(new String[] {"guest=chat.moderate"});
        config.get(LostTalesConfig.CATEGORY_CHANNELS + Configuration.CATEGORY_SPLITTER + "more",
                "gates", new String[0]).set(new String[0]);
        config.get(LostTalesConfig.CATEGORY_CHAT, "proximityRadius", 64).set(64);

        List<ServerConfigEntry> entries = ServerConfigSnapshot.fromConfiguration(
                config, ServerConfigSnapshot.EXCLUDED_CATEGORIES,
                Collections.<String>emptySet(), ServerConfigSnapshot.SECRET_KEYS);

        assertEquals("only the chat setting is offered", 1, entries.size());
        assertEquals(LostTalesConfig.CATEGORY_CHAT, entries.get(0).getCategory());
        assertEquals(LostTalesConfig.CATEGORY_ROLES,
                ServerConfigSnapshot.rootCategory("Roles.extra"));
        assertEquals(LostTalesConfig.CATEGORY_CHAT,
                ServerConfigSnapshot.rootCategory(LostTalesConfig.CATEGORY_CHAT));
    }

    @Test
    public void aSecretIsBlankedWhateverTheCaseOfItsKey() {
        Configuration config = new Configuration();
        config.get(LostTalesConfig.CATEGORY_DISCORD, "BOTTOKEN", "").set("hunter2");
        config.get(LostTalesConfig.CATEGORY_DISCORD, "CHANNELLINKS",
                new String[0]).set(new String[] {"ooc=BIDIRECTIONAL;channel=1"});

        List<ServerConfigEntry> entries = ServerConfigSnapshot.fromConfiguration(
                config, ServerConfigSnapshot.EXCLUDED_CATEGORIES,
                ServerConfigSnapshot.COMMAND_KEYS, ServerConfigSnapshot.SECRET_KEYS);

        assertEquals("the links stay off, the token is offered blank", 1, entries.size());
        ServerConfigEntry token = entries.get(0);
        assertTrue(token.isSecret());
        assertEquals(Collections.singletonList(""), token.getValues());
    }

    @Test
    public void theDiscordLinksAreNotOnTheSettingsSurface() {
        Configuration config = new Configuration();
        config.get(LostTalesConfig.CATEGORY_DISCORD, "channelLinks",
                new String[0]).set(new String[] {
                        "ooc=BIDIRECTIONAL;channel=1;webhook=https://discord.com/api/webhooks/1/x"});
        config.get(LostTalesConfig.CATEGORY_DISCORD, "enabled", false).set(true);

        List<ServerConfigEntry> entries = ServerConfigSnapshot.fromConfiguration(
                config, ServerConfigSnapshot.EXCLUDED_CATEGORIES,
                ServerConfigSnapshot.COMMAND_KEYS, ServerConfigSnapshot.SECRET_KEYS);

        assertNull(ServerConfigSnapshot.find(entries,
                LostTalesConfig.CATEGORY_DISCORD, "channelLinks"));
        assertEquals("the bridge's other settings still are", 1, entries.size());
        assertEquals("enabled", entries.get(0).getKey());
    }

    @Test
    public void everyAuthorizationCategoryIsExcludedAlongsideTheClientS() {
        for (String category : ServerConfigSnapshot.AUTHORIZATION_CATEGORIES) {
            assertTrue(category + " is excluded",
                    ServerConfigSnapshot.EXCLUDED_CATEGORIES.contains(
                            category.toLowerCase(Locale.ROOT)));
        }
        for (String category : ServerConfigSnapshot.CLIENT_CATEGORIES) {
            assertTrue(category + " is excluded",
                    ServerConfigSnapshot.EXCLUDED_CATEGORIES.contains(
                            category.toLowerCase(Locale.ROOT)));
        }
        assertFalse("the two sets name different categories",
                ServerConfigSnapshot.AUTHORIZATION_CATEGORIES.contains(
                        LostTalesConfig.CATEGORY_CLIENT));
    }

}
