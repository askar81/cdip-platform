package com.cdip.producer.adapter;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;

/**
 * STR-12: the universal file-encoding check every adapter can reuse. Fixed-width is the format
 * that needs it most - its columns are byte/character positions, so a file in the wrong encoding
 * does not just corrupt text, it misaligns every field after the first multi-byte character - but
 * nothing here is fixed-width-specific.
 */
public final class Encodings {

    private Encodings() {
    }

    /** @return true if {@code content} decodes under {@code charset} with no substitution */
    public static boolean isCleanlyDecodable(byte[] content, Charset charset) {
        try {
            charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
