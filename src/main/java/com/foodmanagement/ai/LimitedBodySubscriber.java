package com.foodmanagement.ai;

import java.io.ByteArrayOutputStream;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/** Limits bytes as they arrive, even for chunked responses without a Content-Length. */
final class LimitedBodySubscriber implements HttpResponse.BodySubscriber<byte[]> {
    static final int MAX_BYTES = 64 * 1024;
    private final CompletableFuture<byte[]> body = new CompletableFuture<>();
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final AIClientException rejection;
    private Flow.Subscription subscription;

    LimitedBodySubscriber(AIClientException rejection) {
        this.rejection = rejection;
    }

    @Override public CompletionStage<byte[]> getBody() { return body; }

    @Override
    public void onSubscribe(Flow.Subscription subscription) {
        this.subscription = subscription;
        if (rejection != null) {
            // Do not download or expose error pages, even when they echo the request.
            reject(rejection);
        } else {
            subscription.request(1);
        }
    }

    @Override
    public void onNext(List<ByteBuffer> buffers) {
        if (body.isDone()) return;
        for (ByteBuffer buffer : buffers) {
            if (buffer.remaining() > MAX_BYTES - bytes.size()) {
                reject(new AIClientException(AIClientException.Reason.RESPONSE_TOO_LARGE));
                return;
            }
            byte[] chunk = new byte[buffer.remaining()];
            buffer.get(chunk);
            bytes.writeBytes(chunk);
        }
        subscription.request(1);
    }

    private void reject(AIClientException failure) {
        body.completeExceptionally(failure);
        subscription.cancel();
    }

    @Override public void onError(Throwable failure) { body.completeExceptionally(failure); }

    @Override public void onComplete() { body.complete(bytes.toByteArray()); }
}
