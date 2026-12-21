package com.ninuna.losttales.chat;

import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissionCatalog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatPermissionConfigTest {

    private final List<String> warnings = new ArrayList<String>();
    private final ChatRoleConfig.Warnings collect = new ChatRoleConfig.Warnings() {
        @Override
        public void warn(String message) {
            warnings.add(message);
        }
    };

    @Before
    public void setUp() {
        warnings.clear();
    }

    @After
    public void tearDown() {
        LostTalesPermissionCatalog.install(LostTalesPermissionCatalog.empty());
    }

    @Test
    public void aPermissionNamesTheCapabilitiesItReaches() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(new String[] {
                "keeper=capability:chat.moderate;capability:chat.server_log.read",
                "builder=capability:mapmarker.manage",
        }, collect);
        assertTrue(warnings.toString(), warnings.isEmpty());
        assertEquals(Arrays.asList("keeper", "builder"), catalog.ids());
        assertTrue(catalog.reaches("keeper", LostTalesCapability.CHAT_SERVER_LOG_READ));
        assertTrue(catalog.reaches("keeper", LostTalesCapability.CHAT_MODERATE));
        assertFalse(catalog.reaches("keeper", LostTalesCapability.MAPMARKER_MANAGE));
    }

    @Test
    public void idsAreReadWhateverTheirCase() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(
                new String[] {"Keeper=capability:Chat.Moderate"}, collect);
        assertTrue(warnings.toString(), warnings.isEmpty());
        assertTrue(catalog.isDefined("keeper"));
        assertTrue(catalog.isDefined("KEEPER"));
        assertTrue(catalog.reaches("KeEpEr", LostTalesCapability.CHAT_MODERATE));
    }

    @Test
    public void anUnknownCapabilityCostsOnlyItself() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(
                new String[] {"keeper=capability:chat.moderate;"
                        + "capability:fly.to.the.moon"}, collect);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("fly.to.the.moon"));
        assertTrue(catalog.isDefined("keeper"));
        assertTrue(catalog.reaches("keeper", LostTalesCapability.CHAT_MODERATE));
    }

    @Test
    public void aPermissionReachingNothingIsKeptAndAllowsNothing() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(
                new String[] {"hollow=capability:fly.to.the.moon", "bare="}, collect);
        assertEquals(warnings.toString(), 3, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("fly.to.the.moon"));
        assertTrue(warnings.get(1), warnings.get(1).contains("does nothing"));
        assertTrue(warnings.get(2), warnings.get(2).contains("does nothing"));
        assertTrue(catalog.isDefined("hollow"));
        assertTrue(catalog.isDefined("bare"));
        for (LostTalesCapability capability : LostTalesCapability.all()) {
            assertFalse(catalog.reaches("hollow", capability));
            assertFalse(catalog.reaches("bare", capability));
        }
    }

    @Test
    public void aPermissionListedTwiceKeepsTheFirst() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(new String[] {
                "keeper=capability:chat.moderate",
                "keeper=capability:server.config",
        }, collect);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("twice"));
        assertTrue(catalog.reaches("keeper", LostTalesCapability.CHAT_MODERATE));
        assertFalse(catalog.reaches("keeper", LostTalesCapability.SERVER_CONFIG));
    }

    @Test
    public void anUnusableIdIsSkipped() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(new String[] {
                "a keeper=capability:chat.moderate",
                "keeper=capability:chat.moderate",
        }, collect);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("usable id"));
        assertEquals(Arrays.asList("keeper"), catalog.ids());
    }

    @Test
    public void blanksAndCommentsAreSkippedSilently() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(new String[] {
                "", "   ", "# keeper=capability:chat.moderate",
                "keeper=capability:chat.moderate",
        }, collect);
        assertTrue(warnings.toString(), warnings.isEmpty());
        assertEquals(Arrays.asList("keeper"), catalog.ids());
    }

    @Test
    public void noEntriesLeaveEveryGrantReadAsACapability() {
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(null, collect);
        assertTrue(warnings.isEmpty());
        assertTrue(catalog.ids().isEmpty());
        assertTrue(catalog.reaches("chat.moderate", LostTalesCapability.CHAT_MODERATE));
        assertFalse(catalog.reaches("chat.moderate", LostTalesCapability.SERVER_CONFIG));
        assertTrue(catalog.isKnown("chat.moderate"));
        assertFalse(catalog.isKnown("build.everything"));
    }

    @Test
    public void tooManyPermissionsAreDropped() {
        List<String> entries = new ArrayList<String>();
        for (int index = 0; index <= LostTalesPermissionCatalog.MAX_PERMISSIONS; index++) {
            entries.add("p" + index + "=capability:chat.moderate");
        }
        LostTalesPermissionCatalog catalog = ChatRoleConfig.parsePermissions(
                entries.toArray(new String[entries.size()]), collect);
        assertEquals(LostTalesPermissionCatalog.MAX_PERMISSIONS, catalog.ids().size());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("permissions are configured"));
    }
}
