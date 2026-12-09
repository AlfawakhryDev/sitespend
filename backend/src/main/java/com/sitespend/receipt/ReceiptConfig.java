package com.sitespend.receipt;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class ReceiptConfig {

    @Bean
    public ReceiptStore receiptStore(@Value("${app.receipts.bucket:}") String bucket) {
        if (bucket == null || bucket.isBlank()) {
            return new InMemoryReceiptStore();
        }
        return new S3ReceiptStore(S3Client.create(), S3Presigner.create(), bucket);
    }
}
