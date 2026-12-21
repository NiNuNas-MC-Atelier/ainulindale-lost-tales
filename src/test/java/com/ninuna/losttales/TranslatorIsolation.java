package com.ninuna.losttales;

import com.ninuna.losttales.util.LostTalesCloseables;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.StringTranslate;
import org.junit.rules.ExternalResource;

// StringTranslate keeps one table for the whole run and inject adds to it for good. Classes that
// inject words use this @ClassRule, so tests pass in any order, which differs between Windows and
// the GitHub build.
public final class TranslatorIsolation extends ExternalResource {

    private static final String VANILLA_WORDS =
            "/assets/minecraft/lang/en_US.lang";

    @Override
    protected void before() {
        reset();
    }

    @Override
    protected void after() {
        reset();
    }

    public static void reset() {
        Map<String, String> words = new HashMap<String, String>();
        InputStream in = StringTranslate.class.getResourceAsStream(VANILLA_WORDS);
        if (in != null) {
            try {
                words = StringTranslate.parseLangFile(in);
            } finally {
                LostTalesCloseables.closeQuietly(in);
            }
        }
        StringTranslate.replaceWith(words);
    }
}
