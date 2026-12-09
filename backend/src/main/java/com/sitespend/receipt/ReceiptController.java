package com.sitespend.receipt;

import com.sitespend.ai.AiDtos.ExtractedReceipt;
import com.sitespend.ai.AiDtos.ReceiptUpload;
import com.sitespend.ai.AiUnavailableException;
import com.sitespend.ai.ReceiptExtractor;
import com.sitespend.auth.AuthUser;
import com.sitespend.common.BusinessRuleException;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Upload a receipt: stored privately under the company's prefix, then read by AI to pre-fill the expense. */
@RestController
public class ReceiptController {

    private final ReceiptStore store;
    private final ReceiptExtractor extractor;

    public ReceiptController(ReceiptStore store, ReceiptExtractor extractor) {
        this.store = store;
        this.extractor = extractor;
    }

    @PostMapping("/api/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SITE_MANAGER','OWNER')")
    public ReceiptUpload upload(@RequestParam("file") MultipartFile file, @AuthenticationPrincipal AuthUser caller) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessRuleException("Could not read the uploaded file");
        }
        ReceiptFiles.Kind kind = ReceiptFiles.detect(bytes);
        String key = caller.companyId() + "/" + UUID.randomUUID() + "." + kind.extension();
        store.put(key, bytes, kind.mediaType());

        try {
            ExtractedReceipt extracted = extractor.extract(caller.companyId(), bytes, kind.mediaType());
            return new ReceiptUpload(key, extracted, null);
        } catch (AiUnavailableException e) {
            return new ReceiptUpload(key, null, e.getMessage());
        }
    }
}
