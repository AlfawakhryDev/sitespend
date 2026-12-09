package com.sitespend.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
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

/** Calls Claude on Amazon Bedrock through the Converse API, using the EU cross-Region inference profile. */
public class BedrockAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(BedrockAiClient.class);

    private final BedrockRuntimeClient client;
    private final String modelId;

    public BedrockAiClient(BedrockRuntimeClient client, String modelId) {
        this.client = client;
        this.modelId = modelId;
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

        ConverseRequest converse = ConverseRequest.builder()
                .modelId(modelId)
                .system(SystemContentBlock.fromText(request.system()))
                .messages(Message.builder().role(ConversationRole.USER).content(content).build())
                .inferenceConfig(InferenceConfiguration.builder()
                        .maxTokens(request.maxTokens())
                        .temperature(0.0f)
                        .build())
                .build();
        try {
            ConverseResponse response = client.converse(converse);
            String text = response.output().message().content().stream()
                    .map(ContentBlock::text)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining());
            int in = response.usage() == null || response.usage().inputTokens() == null ? 0 : response.usage().inputTokens();
            int out = response.usage() == null || response.usage().outputTokens() == null ? 0 : response.usage().outputTokens();
            return new AiResponse(text, in, out);
        } catch (SdkException ex) {
            log.warn("Bedrock call failed: {}", ex.getMessage());
            throw new AiUnavailableException("The AI assistant is temporarily unavailable. Please try again.");
        }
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
