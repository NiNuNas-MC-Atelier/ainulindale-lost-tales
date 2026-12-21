package com.ninuna.losttales.network.packet.fellowship;

import com.ninuna.losttales.network.packet.LostTalesPacketCodec;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipNames;
import java.nio.charset.Charset;

final class FellowshipPacketCodec {

    static final int MAX_NAME_BYTES = 256;
    static final int MAX_FELLOWSHIP_NAME_BYTES = Fellowship.MAX_NAME_LENGTH * 4;
    static final int MAX_ERROR_ID_BYTES = 64;
    static final Charset UTF_8 = Charset.forName("UTF-8");

    private FellowshipPacketCodec() {}

    static String shownName(String sent) {
        return FellowshipNames.shown(sent);
    }

    static final class DecodeException
            extends LostTalesPacketCodec.DecodeException {
        private static final long serialVersionUID = 1L;

        DecodeException(String message) {
            super(message);
        }
    }
}
