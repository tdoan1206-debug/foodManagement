package com.foodmanagement.ai;

import com.foodmanagement.ai.AIConversationMessage.Role;
import com.foodmanagement.ai.AIRecommendationResult.Failure;
import com.foodmanagement.ai.AIRecommendationResult.Source;
import com.foodmanagement.ai.AIRecommendationResult.Status;
import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.OrderPricingService;
import com.foodmanagement.service.SalesAccess;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/** Backend-only assistant orchestration. It reads the menu before and after the network call and never mutates POS data. */
public final class AIRecommendationService implements AIRecommendationGateway, AutoCloseable {
    public static final int MAX_USER_CODE_POINTS = AIRecommendationGateway.MAX_USER_CODE_POINTS;
    public static final Duration REQUEST_COOLDOWN = Duration.ofSeconds(3);
    private static final Duration COOLDOWN_NANOS = Duration.ofSeconds(3);
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();

    private final FoodService foods;
    private final CategoryService categories;
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final AIClient client;
    private final OrderPricingService pricing;
    private final AIPromptBuilder prompts;
    private final AIRecommendationValidator validator;
    private final LocalRecommendationEngine localEngine;
    private final Clock clock;
    private final LongSupplier nanoTime;
    private final ExecutorService worker;
    private final AutoCloseable sessionSubscription;
    private final Object gate = new Object();
    private RequestState active;
    private UserSession conversationOwner;
    private List<AIConversationMessage> conversation = List.of();
    private boolean hasStartedRequest;
    private long lastRequestStart;
    private boolean closed;

    public AIRecommendationService(FoodService foods, CategoryService categories, AccountRepository accounts,
                                   SessionManager sessions, AIClient client) {
        this(foods, categories, accounts, sessions, client, new OrderPricingService(), Clock.systemDefaultZone(),
                System::nanoTime, Executors.newSingleThreadExecutor(task -> {
                    Thread thread = new Thread(task, "foodmanagement-ai-assistant");
                    thread.setDaemon(true);
                    return thread;
                }));
    }

    /** Clock and monotonic time injection make promotion expiry and cooldown deterministic in unit tests. */
    public AIRecommendationService(FoodService foods, CategoryService categories, AccountRepository accounts,
                                   SessionManager sessions, AIClient client, OrderPricingService pricing,
                                   Clock clock, LongSupplier nanoTime, ExecutorService worker) {
        this.foods = Objects.requireNonNull(foods);
        this.categories = Objects.requireNonNull(categories);
        this.accounts = Objects.requireNonNull(accounts);
        this.sessions = Objects.requireNonNull(sessions);
        this.client = Objects.requireNonNull(client);
        this.pricing = Objects.requireNonNull(pricing);
        this.clock = Objects.requireNonNull(clock);
        this.nanoTime = Objects.requireNonNull(nanoTime);
        this.worker = Objects.requireNonNull(worker);
        this.prompts = new AIPromptBuilder();
        this.validator = new AIRecommendationValidator(pricing);
        this.localEngine = new LocalRecommendationEngine(pricing);
        this.sessionSubscription = sessions.addSessionChangeListener(this::onSessionChanged);
    }

    @Override
    public CompletableFuture<AIRecommendationResult> recommend(AIRecommendationRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()
                || request.message().codePointCount(0, request.message().length()) > MAX_USER_CODE_POINTS) {
            return completed(Status.INVALID_REQUEST, "Nhập nội dung tối đa 500 ký tự để tiếp tục.", Failure.OTHER);
        }
        UserSession session = sessions.current().orElse(null);
        if (session == null) return completed(Status.UNAUTHENTICATED, "Vui lòng đăng nhập để dùng trợ lý AI.", Failure.INVALID_SESSION);
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            return completed(Status.UNAUTHENTICATED, "Tài khoản không có quyền dùng trợ lý AI.", Failure.INVALID_SESSION);
        }
        AIBudgetParser.Result parsedBudget = AIBudgetParser.parse(request.message());
        if (parsedBudget.state() == AIBudgetParser.State.OUT_OF_RANGE) {
            return completed(Status.INVALID_REQUEST, "Ngân sách vượt giới hạn hỗ trợ.", Failure.OTHER);
        }
        if (parsedBudget.state() == AIBudgetParser.State.AMBIGUOUS) {
            return completed(Status.CLARIFICATION_REQUIRED,
                    "Bạn muốn đặt ngân sách bao nhiêu? Hãy ghi rõ số tiền, ví dụ 100.000 đồng.", null);
        }
        synchronized (gate) {
            if (closed) return completed(Status.SERVICE_ERROR, "Trợ lý AI đã được đóng.", Failure.OTHER);
            if (active != null) return completed(Status.BUSY, "Đang xử lý một yêu cầu AI khác. Vui lòng chờ.", Failure.REQUEST_IN_PROGRESS);
            if (conversationOwner != session) {
                conversationOwner = session;
                conversation = List.of();
            }
            AIConversationContext history = new AIConversationContext(conversation);
            BigDecimal budgetAmount = parsedBudget.amount();
            if (parsedBudget.state() == AIBudgetParser.State.NONE
                    && LocalRecommendationEngine.isContinuation(request.message())) {
                String previous = lastUserMessage(history);
                if (previous != null) {
                    AIBudgetParser.Result inherited = AIBudgetParser.parse(previous);
                    if (inherited.state() == AIBudgetParser.State.OUT_OF_RANGE) {
                        return completed(Status.INVALID_REQUEST, "Ngân sách vượt giới hạn hỗ trợ.", Failure.OTHER);
                    }
                    if (inherited.state() == AIBudgetParser.State.AMBIGUOUS) {
                        return completed(Status.CLARIFICATION_REQUIRED,
                                "Bạn muốn đặt ngân sách bao nhiêu? Hãy ghi rõ số tiền, ví dụ 100.000 đồng.", null);
                    }
                    if (inherited.state() == AIBudgetParser.State.RESOLVED) budgetAmount = inherited.amount();
                }
            }
            long now = nanoTime.getAsLong();
            if (hasStartedRequest && now - lastRequestStart < COOLDOWN_NANOS.toNanos()) {
                return completed(Status.COOLDOWN, "Vui lòng chờ một chút trước yêu cầu AI tiếp theo.", Failure.COOLDOWN);
            }
            hasStartedRequest = true;
            lastRequestStart = now;
            RequestState state = new RequestState(session, request.message(), budgetAmount);
            state.history = history;
            state.localQuery = LocalRecommendationEngine.contextualQuery(request.message(), history.messages());
            active = state;
            state.output.whenComplete((result, error) -> {
                if (state.output.isCancelled()) cancelState(state, false);
            });
            try {
                state.preparation = worker.submit(() -> prepare(state));
            } catch (RejectedExecutionException rejected) {
                active = null;
                return completed(Status.SERVICE_ERROR, "Trợ lý AI hiện không thể xử lý yêu cầu.", Failure.OTHER);
            }
            return state.output;
        }
    }

    @Override
    public boolean isBusy() {
        synchronized (gate) { return active != null; }
    }

    public void startNewConversation() {
        clearConversation();
    }

    @Override
    public void clearConversation() {
        RequestState pending;
        synchronized (gate) {
            conversation = List.of();
            conversationOwner = sessions.current().orElse(null);
            pending = active;
        }
        if (pending != null) cancelState(pending, true);
    }

    @Override
    public boolean cancelCurrentRequest() {
        RequestState pending;
        synchronized (gate) { pending = active; }
        return pending != null && cancelState(pending, true);
    }

    private void prepare(RequestState state) {
        if (!isActive(state)) return;
        AIMenuData sentMenu;
        try {
            requireValidSession(state.session);
            sentMenu = readMenu(state.message, state.budget);
            if (!isActive(state)) return;
            if (sentMenu.entries().isEmpty()) {
                complete(state, result(Status.NO_ELIGIBLE_ITEMS, "Hiện chưa có món hợp lệ đang được bán.",
                        List.of(), List.of(), null, Source.NONE), false);
                return;
            }
            AIMenuContext bounded = bounded(sentMenu, state.localQuery, state.budget);
            state.sentMenu = selectedEntries(sentMenu, bounded);
            requireValidSession(state.session);
        } catch (SecurityException failure) {
            complete(state, result(Status.UNAUTHENTICATED, "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.",
                    List.of(), List.of(), Failure.INVALID_SESSION, Source.NONE), false);
            return;
        } catch (SQLException failure) {
            complete(state, result(Status.SERVICE_ERROR, "Không đọc được thực đơn hiện tại. Vui lòng thử lại.",
                    List.of(), List.of(), Failure.DATABASE_UNAVAILABLE, Source.NONE), false);
            return;
        } catch (RuntimeException failure) {
            complete(state, result(Status.SERVICE_ERROR, "Không thể xử lý yêu cầu AI lúc này.",
                    List.of(), List.of(), Failure.OTHER, Source.NONE), false);
            return;
        }
        if (!isActive(state)) return;
        if (LocalRecommendationEngine.isDietarySafetyConcern(state.localQuery)) {
            try {
                requireValidSession(state.session);
                complete(state, new AIRecommendationResult(Status.CLARIFICATION_REQUIRED, Source.LOCAL_FALLBACK,
                        "Thực đơn chưa có thông tin thành phần hoặc dị ứng đã xác minh. Vui lòng kiểm tra với nhân viên hoặc nhà bếp.",
                        List.of(), List.of(), Failure.MENU_METADATA_UNAVAILABLE), true);
            } catch (SecurityException failure) {
                complete(state, result(Status.UNAUTHENTICATED,
                        "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.", List.of(), List.of(),
                        Failure.INVALID_SESSION, Source.NONE), false);
            } catch (SQLException failure) {
                complete(state, result(Status.SERVICE_ERROR, "Không thể xác minh phiên đăng nhập.",
                        List.of(), List.of(), Failure.DATABASE_UNAVAILABLE, Source.NONE), false);
            }
            return;
        }
        try {
            Optional<AIClientException.Reason> configurationFailure = client.configurationFailure();
            if (configurationFailure.isPresent()) {
                runLocalFallback(state, fromClientFailure(configurationFailure.get()).failure());
                return;
            }
            String budgetText = state.budget == null ? null : state.budget.toPlainString();
            AIMenuContext bounded = bounded(sentMenu, state.localQuery, state.budget);
            AIClient.Request aiRequest = new AIClient.Request(
                    prompts.build(bounded, state.history, state.message, budgetText),
                    AIPromptBuilder.responseSchema(), prompts.systemInstructions());
            requireValidSession(state.session);
            CompletableFuture<AIClient.Response> aiFuture = client.generate(aiRequest);
            if (aiFuture == null) throw new IllegalStateException("AI client returned no future.");
            state.aiFuture = aiFuture;
            if (state.cancelled.get() || !isActive(state)) {
                aiFuture.cancel(true);
                return;
            }
            aiFuture.whenComplete((response, failure) -> submitWorker(() -> finishResponse(state, response, failure)));
        } catch (SecurityException failure) {
            complete(state, result(Status.UNAUTHENTICATED, "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.",
                    List.of(), List.of(), Failure.INVALID_SESSION, Source.NONE), false);
        } catch (SQLException databaseFailure) {
            complete(state, result(Status.SERVICE_ERROR, "Không thể xác minh phiên đăng nhập.",
                    List.of(), List.of(), Failure.DATABASE_UNAVAILABLE, Source.NONE), false);
        } catch (RuntimeException providerFailure) {
            runLocalFallback(state, Failure.OTHER);
        }
    }

    private void finishResponse(RequestState state, AIClient.Response response, Throwable failure) {
        if (!isActive(state)) return;
        if (failure != null) {
            Throwable cause = unwrap(failure);
            if (cause instanceof CancellationException) {
                complete(state, result(Status.CANCELLED, "Yêu cầu đã được hủy.", List.of(), List.of(),
                        Failure.CANCELLED, Source.NONE), false);
            } else if (cause instanceof AIClientException aiFailure) {
                if (aiFailure.reason() == AIClientException.Reason.CANCELLED) {
                    complete(state, result(Status.CANCELLED, "Yêu cầu đã được hủy.", List.of(), List.of(),
                            Failure.CANCELLED, Source.NONE), false);
                } else {
                    runLocalFallback(state, fromClientFailure(aiFailure.reason()).failure());
                }
            } else {
                runLocalFallback(state, Failure.OTHER);
            }
            return;
        }
        if (response == null || response.output() == null) {
            runLocalFallback(state, Failure.INVALID_RESPONSE);
            return;
        }
        try {
            requireValidSession(state.session);
            AIMenuData currentMenu = readMenu(state.message, state.budget);
            if (!isActive(state)) return;
            LocalDateTime now = LocalDateTime.now(clock);
            AIRecommendationValidator.Validation validation = validator.validate(response.output(), state.sentMenu,
                    currentMenu.entries(), state.budget, now, Source.GEMINI);
            requireValidSession(state.session);
            if (validation.result().status() == Status.SERVICE_ERROR || !validation.result().warnings().isEmpty()) {
                Failure trigger = validation.result().failure() == null
                        ? Failure.VALIDATION_FAILED : validation.result().failure();
                runLocalFallback(state, trigger);
                return;
            }
            complete(state, validation.result(), isConversationResult(validation.result().status()));
        } catch (SecurityException failureOnSession) {
            complete(state, result(Status.UNAUTHENTICATED, "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.",
                    List.of(), List.of(), Failure.INVALID_SESSION, Source.NONE), false);
        } catch (SQLException databaseFailure) {
            complete(state, result(Status.SERVICE_ERROR, "Không thể xác minh thực đơn hiện tại. Vui lòng thử lại.",
                    List.of(), List.of(), Failure.DATABASE_UNAVAILABLE, Source.NONE), false);
        } catch (RuntimeException invalidResponse) {
            runLocalFallback(state, Failure.INVALID_RESPONSE);
        }
    }

    private void runLocalFallback(RequestState state, Failure trigger) {
        if (!isActive(state)) return;
        try {
            requireValidSession(state.session);
            AIMenuData current = readMenu(state.message, state.budget);
            if (!isActive(state)) return;
            if (current.entries().isEmpty()) {
                complete(state, result(Status.NO_ELIGIBLE_ITEMS,
                        "Gemini không khả dụng và hiện chưa có món hợp lệ trong thực đơn.", List.of(), List.of(),
                        trigger, Source.LOCAL_FALLBACK), true);
                return;
            }
            AIMenuContext bounded = bounded(current, state.localQuery, state.budget);
            List<AIMenuData.Entry> candidates = selectedEntries(current, bounded);
            LocalDateTime now = LocalDateTime.now(clock);
            com.google.gson.JsonObject generated = localEngine.recommend(state.localQuery, candidates,
                    state.budget, state.history.messages(), now);
            requireValidSession(state.session);
            if (!isActive(state)) return;
            AIRecommendationValidator.Validation validation = validator.validate(generated, candidates,
                    candidates, state.budget, now, Source.LOCAL_FALLBACK);
            AIRecommendationResult checked = validation.result();
            if (checked.status() == Status.SERVICE_ERROR) {
                complete(state, result(Status.SERVICE_ERROR,
                        "Gemini không khả dụng và không thể tạo gợi ý hợp lệ từ thực đơn.", List.of(),
                        checked.warnings(), checked.failure(), Source.LOCAL_FALLBACK), false);
                return;
            }
            requireValidSession(state.session);
            String prefix = trigger == Failure.MISSING_API_KEY || trigger == Failure.INVALID_CONFIGURATION
                    ? "Đang sử dụng chế độ gợi ý từ thực đơn. "
                    : "Gemini hiện không khả dụng. Hệ thống đang gợi ý từ thực đơn hiện tại. ";
            if (checked.failure() == Failure.MENU_METADATA_UNAVAILABLE) prefix = "";
            AIRecommendationResult local = new AIRecommendationResult(checked.status(), Source.LOCAL_FALLBACK,
                    prefix + checked.message(), checked.recommendations(), checked.warnings(), trigger);
            complete(state, local, isConversationResult(local.status()));
        } catch (SecurityException invalidSession) {
            complete(state, result(Status.UNAUTHENTICATED, "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.",
                    List.of(), List.of(), Failure.INVALID_SESSION, Source.NONE), false);
        } catch (SQLException databaseFailure) {
            complete(state, result(Status.SERVICE_ERROR, "Không thể tải thực đơn để tạo gợi ý. Vui lòng thử lại.",
                    List.of(), List.of(), Failure.DATABASE_UNAVAILABLE, Source.NONE), false);
        } catch (RuntimeException localFailure) {
            complete(state, result(Status.SERVICE_ERROR,
                    "Gemini không khả dụng và hệ thống chưa thể tạo gợi ý từ thực đơn hiện tại.",
                    List.of(), List.of(), Failure.OTHER, Source.LOCAL_FALLBACK), false);
        }
    }

    private static boolean isConversationResult(Status status) {
        return status == Status.ANSWER || status == Status.RECOMMENDATIONS
                || status == Status.NO_MATCH || status == Status.CLARIFICATION_REQUIRED;
    }

    private static String lastUserMessage(AIConversationContext history) {
        for (int i = history.messages().size() - 1; i >= 0; i--) {
            AIConversationMessage message = history.messages().get(i);
            if (message.role() == Role.USER) return message.content();
        }
        return null;
    }

    private AIMenuData readMenu(String message, BigDecimal budget) throws SQLException {
        SalesAccess.require(accounts, sessions);
        LocalDateTime now = LocalDateTime.now(clock);
        List<Category> activeCategories = categories.findActiveForSales();
        Map<Long, Category> byCategory = new HashMap<>();
        for (Category category : activeCategories) if (category.active()) byCategory.put(category.id(), category);
        List<SalesMenuItem> available = foods.findAvailableForSales();
        List<AIMenuData.Entry> entries = new ArrayList<>();
        for (SalesMenuItem source : available) {
            if (source == null || source.food() == null) continue;
            Food food = source.food();
            Category category = byCategory.get(food.categoryId());
            if (category == null || !food.available() || food.id() <= 0 || food.name() == null
                    || food.name().isBlank() || food.price() == null) continue;
            Promotion promotion = source.promotion();
            Long promotionId = promotion == null ? null : promotion.id();
            OrderPricingService.PriceEstimate estimate;
            try {
                estimate = pricing.estimate(food.price(), 1, promotionId, promotion, now);
            } catch (RuntimeException invalidPriceOrPromotion) {
                continue;
            }
            AIMenuContext.Item promptItem = new AIMenuContext.Item(food.id(), food.name(), category.name(),
                    food.description(), food.price().setScale(2),
                    estimate.promotion() == null ? null : estimate.promotion().name(),
                    estimate.promotion() == null ? null : estimate.promotion().discountPercent(),
                    estimate.totalAmount());
            entries.add(new AIMenuData.Entry(food, category, estimate.promotion(), source, promptItem));
        }
        AIMenuContext context = new AIMenuContext(entries.stream().map(AIMenuData.Entry::promptItem).toList(), now);
        return new AIMenuData(context, entries);
    }

    private AIMenuContext bounded(AIMenuData menu, String message, BigDecimal budget) {
        List<AIMenuContext.Item> selected = AIMenuSelector.select(menu.context().items(), message, budget);
        return new AIMenuContext(selected, menu.context().referenceTime());
    }

    private List<AIMenuData.Entry> selectedEntries(AIMenuData menu, AIMenuContext selected) {
        Map<Long, AIMenuData.Entry> byId = new HashMap<>();
        menu.entries().forEach(entry -> byId.put(entry.food().id(), entry));
        return selected.items().stream().map(item -> byId.get(item.foodId())).filter(Objects::nonNull).toList();
    }

    private void requireValidSession(UserSession expected) throws SQLException {
        sessions.requireCurrent(expected);
        UserSession checked = SalesAccess.require(accounts, sessions);
        sessions.requireCurrent(expected);
        if (checked != expected) throw new SecurityException("Phiên đăng nhập đã thay đổi.");
    }

    private void complete(RequestState state, AIRecommendationResult result, boolean commitConversation) {
        boolean complete;
        synchronized (gate) {
            complete = active == state && !state.cancelled.get();
            if (!complete) return;
            if (!sessions.isCurrent(state.session)) {
                result = result(Status.UNAUTHENTICATED, "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.",
                        List.of(), List.of(), Failure.INVALID_SESSION);
                commitConversation = false;
            }
            if (commitConversation) appendConversation(state, result);
            active = null;
        }
        state.output.complete(result);
    }

    private void appendConversation(RequestState state, AIRecommendationResult result) {
        List<AIConversationMessage> next = new ArrayList<>(conversation);
        next.add(new AIConversationMessage(Role.USER, state.message));
        String assistant = result.message();
        if (!result.recommendations().isEmpty()) {
            List<HistoryOption> verified = result.recommendations().stream().map(option -> new HistoryOption(
                    option.title(), option.items().stream().map(item -> new HistoryItem(item.foodId(), item.quantity())).toList()))
                    .toList();
            assistant += "\nVerified menu selections: " + JSON.toJson(verified);
        }
        next.add(new AIConversationMessage(Role.ASSISTANT, assistant));
        if (next.size() > AIConversationContext.MAX_TURNS * 2) {
            next = new ArrayList<>(next.subList(next.size() - AIConversationContext.MAX_TURNS * 2, next.size()));
        }
        conversation = List.copyOf(next);
        conversationOwner = state.session;
    }

    private void onSessionChanged(UserSession current) {
        RequestState pending = null;
        synchronized (gate) {
            if (conversationOwner != current) {
                conversationOwner = current;
                conversation = List.of();
            }
            if (active != null && active.session != current) pending = active;
        }
        if (pending != null) cancelState(pending, true);
    }

    private boolean cancelState(RequestState state, boolean completeAsStatus) {
        synchronized (gate) {
            if (active != state || !state.cancelled.compareAndSet(false, true)) return false;
            active = null;
        }
        Future<?> preparation = state.preparation;
        if (preparation != null) preparation.cancel(true);
        CompletableFuture<AIClient.Response> request = state.aiFuture;
        if (request != null) request.cancel(true);
        if (completeAsStatus) state.output.complete(result(Status.CANCELLED, "Yêu cầu đã được hủy.",
                List.of(), List.of(), Failure.CANCELLED));
        else if (!state.output.isCancelled()) state.output.cancel(false);
        return true;
    }

    private boolean isActive(RequestState state) {
        synchronized (gate) { return active == state && !state.cancelled.get(); }
    }

    private void submitWorker(Runnable task) {
        try { worker.execute(task); }
        catch (RejectedExecutionException ignored) { }
    }

    private AIRecommendationResult fromClientFailure(AIClientException.Reason reason) {
        Failure failure = switch (reason) {
            case MISSING_API_KEY -> Failure.MISSING_API_KEY;
            case INVALID_CONFIG -> Failure.INVALID_CONFIGURATION;
            case TIMEOUT -> Failure.TIMEOUT;
            case NETWORK -> Failure.NETWORK;
            case RATE_LIMITED -> Failure.RATE_LIMITED;
            case SERVICE_UNAVAILABLE, NOT_FOUND -> Failure.SERVICE_UNAVAILABLE;
            case AUTHENTICATION -> Failure.PROVIDER_AUTHENTICATION;
            case HTTP_ERROR, INVALID_REQUEST -> Failure.PROVIDER_ERROR;
            case CANCELLED -> Failure.CANCELLED;
            case INVALID_RESPONSE, EMPTY_RESPONSE, NO_CONTENT, RESPONSE_TOO_LARGE -> Failure.INVALID_RESPONSE;
            default -> Failure.OTHER;
        };
        Status status = reason == AIClientException.Reason.CANCELLED ? Status.CANCELLED : Status.SERVICE_ERROR;
        String message = switch (reason) {
            case MISSING_API_KEY -> "Dịch vụ AI chưa được cấu hình.";
            case AUTHENTICATION -> "Không thể xác thực với dịch vụ AI.";
            case TIMEOUT -> "Dịch vụ AI phản hồi quá lâu. Vui lòng thử lại sau.";
            case RATE_LIMITED -> "Dịch vụ AI đang giới hạn yêu cầu. Vui lòng thử lại sau.";
            case NETWORK -> "Không kết nối được dịch vụ AI. Vui lòng kiểm tra mạng.";
            case CANCELLED -> "Yêu cầu đã được hủy.";
            case INVALID_RESPONSE, EMPTY_RESPONSE, NO_CONTENT, RESPONSE_TOO_LARGE -> "Phản hồi AI không dùng được.";
            case HTTP_ERROR, INVALID_REQUEST -> "Dịch vụ AI trả về phản hồi không dùng được.";
            default -> "Dịch vụ AI tạm thời không khả dụng.";
        };
        return result(status, message, List.of(), List.of(), failure, Source.GEMINI);
    }

    private static Throwable unwrap(Throwable failure) {
        while ((failure instanceof java.util.concurrent.CompletionException
                || failure instanceof java.util.concurrent.ExecutionException) && failure.getCause() != null) {
            failure = failure.getCause();
        }
        return failure;
    }

    private static AIRecommendationResult result(Status status, String message,
                                                 List<AIRecommendationOption> options,
                                                 List<String> warnings, Failure failure) {
        return new AIRecommendationResult(status, Source.NONE, message, options, warnings, failure);
    }

    private static AIRecommendationResult result(Status status, String message,
                                                 List<AIRecommendationOption> options,
                                                 List<String> warnings, Failure failure, Source source) {
        return new AIRecommendationResult(status, source, message, options, warnings, failure);
    }

    private static CompletableFuture<AIRecommendationResult> completed(Status status, String message, Failure failure) {
        return CompletableFuture.completedFuture(result(status, message, List.of(), List.of(), failure));
    }

    @Override
    public void close() {
        RequestState pending;
        synchronized (gate) {
            if (closed) return;
            closed = true;
            pending = active;
        }
        if (pending != null) cancelState(pending, true);
        try { sessionSubscription.close(); }
        catch (Exception ignored) { }
        worker.shutdownNow();
        if (client instanceof AutoCloseable closeable) {
            try { closeable.close(); }
            catch (Exception ignored) { }
        }
    }

    private record HistoryOption(String title, List<HistoryItem> items) { }
    private record HistoryItem(long foodId, int quantity) { }

    private static final class RequestState {
        private final UserSession session;
        private final String message;
        private final BigDecimal budget;
        private final CompletableFuture<AIRecommendationResult> output = new CompletableFuture<>();
        private final AtomicBoolean cancelled = new AtomicBoolean();
        private volatile Future<?> preparation;
        private volatile CompletableFuture<AIClient.Response> aiFuture;
        private volatile AIConversationContext history = AIConversationContext.EMPTY;
        private volatile List<AIMenuData.Entry> sentMenu = List.of();
        private volatile String localQuery;

        private RequestState(UserSession session, String message, BigDecimal budget) {
            this.session = session;
            this.message = message;
            this.budget = budget;
        }
    }
}
