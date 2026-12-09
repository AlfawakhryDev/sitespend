package com.sitespend.receipt;

/** Private receipt storage. Files are never public; viewers get a short-lived link. */
public interface ReceiptStore {

    void put(String key, byte[] bytes, String contentType);

    String temporaryUrl(String key);
}
