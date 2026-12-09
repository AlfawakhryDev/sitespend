package com.sitespend.receipt;

import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Local development and tests: keeps receipts in memory and returns them as data URLs. */
public class InMemoryReceiptStore implements ReceiptStore {

    private record Stored(byte[] bytes, String contentType) {
    }

    private final Map<String, Stored> files = new ConcurrentHashMap<>();

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        files.put(key, new Stored(bytes, contentType));
    }

    @Override
    public String temporaryUrl(String key) {
        Stored s = files.get(key);
        if (s == null) {
            return null;
        }
        return "data:" + s.contentType() + ";base64," + Base64.getEncoder().encodeToString(s.bytes());
    }
}
