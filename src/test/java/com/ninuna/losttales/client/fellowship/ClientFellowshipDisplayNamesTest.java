package com.ninuna.losttales.client.fellowship;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ClientFellowshipDisplayNamesTest {

    @Test
    public void theAccountStandsAfterTheNameWhileShown() {
        assertEquals("Aldric (Steve)",
                ClientFellowshipDisplayNames.named("Aldric", "Steve", true));
        assertEquals("Aldric", ClientFellowshipDisplayNames.named("Aldric", "Steve", false));
    }

    @Test
    public void anAccountUnknownOrTheCharactersOwnNameIsLeftOut() {
        assertEquals("Aldric", ClientFellowshipDisplayNames.named("Aldric", "", true));
        assertEquals("Steve", ClientFellowshipDisplayNames.named("Steve", "steve", true));
        assertEquals("", ClientFellowshipDisplayNames.named(null, "Steve", false));
    }
}
