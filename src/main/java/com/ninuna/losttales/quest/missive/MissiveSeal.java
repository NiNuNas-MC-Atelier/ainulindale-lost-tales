package com.ninuna.losttales.quest.missive;

import com.ninuna.losttales.network.packet.LostTalesMissiveCodec;
import com.ninuna.losttales.network.packet.LostTalesPacketCodec;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class MissiveSeal {
    public static final int LENGTH = 32;

    private static final String ALGORITHM = "HmacSHA256";

    private MissiveSeal() {}

    public static byte[] sign(byte[] key, LostTalesMissiveData missive) {
        return signBytes(key, canonicalBytes(missive));
    }

    public static byte[] signBytes(byte[] key, byte[] content) {
        if (key == null || key.length != LENGTH || content == null) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            return mac.doFinal(content);
        } catch (GeneralSecurityException unavailable) {
            return null;
        }
    }

    public static boolean verifies(byte[] key, LostTalesMissiveData missive, byte[] seal) {
        return verifiesBytes(key, canonicalBytes(missive), seal);
    }

    public static boolean verifiesBytes(byte[] key, byte[] content, byte[] seal) {
        if (seal == null || seal.length != LENGTH) {
            return false;
        }
        byte[] expected = signBytes(key, content);
        return expected != null && MessageDigest.isEqual(expected, seal);
    }

    static byte[] canonicalBytes(LostTalesMissiveData missive) {
        if (missive == null || !missive.isValid() || !LostTalesMissiveCodec.fits(missive)) {
            return null;
        }
        ByteBuf buffer = Unpooled.buffer();
        try {
            LostTalesMissiveCodec.write(buffer, missive);
            buffer.writeLong(missive.getGenerationWorldTime());
            Map<String, String> context = missive.getGenerationContext();
            buffer.writeInt(context.size());
            for (Map.Entry<String, String> entry : context.entrySet()) {
                LostTalesPacketCodec.writeUtf8String(buffer, entry.getKey(),
                        LostTalesMissiveCodec.MAX_KEY_BYTES);
                LostTalesPacketCodec.writeUtf8String(buffer, entry.getValue(),
                        LostTalesMissiveCodec.MAX_VALUE_BYTES);
            }
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } catch (RuntimeException unwritable) {
            return null;
        } finally {
            buffer.release();
        }
    }
}
