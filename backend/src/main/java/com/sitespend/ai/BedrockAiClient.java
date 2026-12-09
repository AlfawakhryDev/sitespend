package com.sitespend.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.AccessDeniedException;
import software.amazon.awssdk.services.bedrockruntime.model.ResourceNotFoundException;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.DocumentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.DocumentFormat;
import software.amazon.awssdk.services.bedrockruntime.model.DocumentSource;
import software.amazon.awssdk.services.bedrockruntime.model.ImageBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ImageFormat;
import software.amazon.awssdk.services.bedrockruntime.model.ImageSource;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;

/**
 * Calls models on Amazon Bedrock through the Converse API, using EU cross-Region inference profiles.
 * Takes an ordered list of approved models and stays on the first one the account is allowed to use,
 * so a model that is not yet enabled for the account degrades to the next one instead of breaking AI.
 */
public class BedrockAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(BedrockAiClient.class);

    private final BedrockRuntimeClient client;
    private final List<String> modelIds;
    private final AtomicInteger current = new AtomicInteger();

    public BedrockAiClient(BedrockRuntimeClient client, List<String> modelIds) {
        if (modelIds.isEmpty()) {
            throw new IllegalArgumentException("At least one model id is required");
        }
        this.client = client;
        this.modelIds = List.copyOf(modelIds);
    }

    @Override
    public AiResponse complete(AiRequest request) {
        List<ContentBlock> content = new ArrayList<>();
        if (request.attachment() != null) {
            SdkBytes bytes = SdkBytes.fromByteArray(request.attachment());
            if ("application/pdf".equals(request.mediaType())) {
                content.add(ContentBlock.fromDocument(DocumentBlock.builder()
                        .format(DocumentFormat.PDF).name("receipt").source(DocumentSource.fromBytes(bytes)).build()));
            } else {
                content.add(ContentBlock.fromImage(ImageBlock.builder()
                        .format(imageFormat(request.mediaType())).source(ImageSource.fromBytes(bytes)).build()));
            }
        }
        content.add(ContentBlock.fromText(request.prompt()));

        for (int i = current.get(); i < modelIds.size(); i++) {
            String modelId = modelIds.get(i);
            try {
                AiResponse response = converse(modelId, request, content);
                if (current.get() != i) {
                    current.set(i);
                    log.info("Using Bedrock model {}", modelId);
                }
                return response;
            } catch (SdkException ex) {
                if (isNotEnabled(ex) && i + 1 < modelIds.size()) {
                    log.warn("Model {} is not available to this account, trying {}", modelId, modelIds.get(i + 1));
                    continue;
                }
                log.warn("Bedrock call failed on {}: {}", modelId, ex.getMessage());
                throw new AiUnavailableException("The AI assistant is temporarily unavailable. Please try again.");
            }
        }
        throw new AiUnavailableException("No AI model is available to this account yet.");
    }

    /** Access or availability errors move to the next model; throttling and outages do not. */
    private static boolean isNotEnabled(SdkException ex) {
        if (ex instanceof AccessDeniedException || ex instanceof ResourceNotFoundException) {
            return true;
        }
        String message = String.valueOf(ex.getMessage()).toLowerCase();
        return message.contains("not available") || message.contains("use case") || message.contains("don't have access")
                || message.contains("not authorized") || message.contains("model identifier is invalid");
    }

    private AiResponse converse(String modelId, AiRequest request, List<ContentBlock> content) {
        ConverseRequest converse = ConverseRequest.builder()
                .modelId(modelId)
                .system(SystemContentBlock.fromText(request.system()))
                .messages(Message.builder().role(ConversationRole.USER).content(content).build())
                .inferenceConfig(InferenceConfiguration.builder()
                        .maxTokens(request.maxTokens())
                        .temperature(0.0f)
                        .build())
                .build();
        ConverseResponse response = client.converse(converse);
        String text = response.output().message().content().stream()
                .map(ContentBlock::text)
                .filter(Objects::nonNull)
                .collect(Collectors.joining());
        int in = response.usage() == null || response.usage().inputTokens() == null ? 0 : response.usage().inputTokens();
        int out = response.usage() == null || response.usage().outputTokens() == null ? 0 : response.usage().outputTokens();
        return new AiResponse(text, in, out);
    }

    private static ImageFormat imageFormat(String mediaType) {
        return switch (mediaType == null ? "" : mediaType) {
            case "image/png" -> ImageFormat.PNG;
            case "image/webp" -> ImageFormat.WEBP;
            case "image/gif" -> ImageFormat.GIF;
            default -> ImageFormat.JPEG;
        };
    }
}
