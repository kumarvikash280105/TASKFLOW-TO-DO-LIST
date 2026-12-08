package com.taskflow.service.impl;

import com.taskflow.dto.ai.StudyPlanItemResponse;
import com.taskflow.dto.ai.StudyPlanRequest;
import com.taskflow.dto.ai.StudyPlanResponse;
import com.taskflow.dto.task.TaskRequest;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.entity.StudyPlan;
import com.taskflow.entity.StudyPlanItem;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.ActivityAction;
import com.taskflow.entity.enums.RecurrenceType;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.StudyPlanItemRepository;
import com.taskflow.repository.StudyPlanRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.AiAssistantService;
import com.taskflow.service.TaskService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiAssistantServiceImpl implements AiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantServiceImpl.class);
    private static final Pattern DURATION_DAYS_PATTERN = Pattern.compile("(\\d{1,2})\\s*(day|days|week|weeks)", Pattern.CASE_INSENSITIVE);

    private record TopicStep(String topic, String dailyTask) {}

    private static final List<TopicStep> JAVA_CURRICULUM = List.of(
        new TopicStep("Core Java & OOP Mastery", "Revise SOLID principles, immutability, equals/hashCode, and polymorphism"),
        new TopicStep("Java Collections & Generics", "Deep-dive ArrayList vs LinkedList, HashMap internals, ConcurrentHashMap, and Comparable/Comparator"),
        new TopicStep("Java 8+ Streams, Lambdas & Optionals", "Solve 6 stream API transformations and custom functional interface problems"),
        new TopicStep("Multithreading, ExecutorService & CompletableFuture", "Practice thread lifecycle, locks, volatile, synchronized, and async pipelines"),
        new TopicStep("JVM Memory Model & Garbage Collection", "Study Heap vs Metaspace, G1GC vs ZGC, memory leaks, and profiling flags"),
        new TopicStep("Exception Handling & Clean Design Patterns", "Implement Singleton, Factory, Builder, Strategy, and Observer cleanly in Java"),
        new TopicStep("SQL Indexing, Transactions & ACID", "Write 8 complex joins, window functions, and analyze EXPLAIN query plans"),
        new TopicStep("Spring Core, IoC Container & Bean Lifecycle", "Review Bean scopes, DI patterns, AOP proxies, and configuration properties"),
        new TopicStep("Spring Boot Auto-Configuration & REST APIs", "Build controller endpoints with @Valid DTOs, global @RestControllerAdvice, and OpenAPI"),
        new TopicStep("Spring Data JPA, Hibernate & N+1 Tuning", "Optimize EntityGraphs, fetch joins, pagination, and Flyway schema migrations"),
        new TopicStep("Spring Security, Sessions, CSRF & Rate Limiting", "Review filter chain, BCrypt password hashing, RBAC, and Bucket4j throttling"),
        new TopicStep("JUnit 5, Mockito & Integration Testing", "Write unit, repository @DataJpaTest, and MockMvc security isolation tests"),
        new TopicStep("Caching, Docker & Microservices Concepts", "Configure Spring Cache, Dockerfile multi-stage builds, and REST resilience"),
        new TopicStep("DSA Coding & System Design Round Prep", "Solve 4 timed coding problems + design URL shortener / task scheduler architecture"),
        new TopicStep("Full Mock Interview & Final Revision", "Complete a 60-minute timed mock interview and review key flashcards")
    );

    private static final List<TopicStep> DSA_CURRICULUM = List.of(
        new TopicStep("Arrays, Prefix Sums & Kadane's Algorithm", "Solve 4 array traversal and subarray problems"),
        new TopicStep("Two Pointers & Sliding Window", "Practice variable and fixed window substring problems"),
        new TopicStep("Hashing & Frequency Maps", "Solve 4 hash-map and set deduplication challenges"),
        new TopicStep("Recursion & Backtracking", "Implement subsets, permutations, and N-Queens patterns"),
        new TopicStep("Stacks, Queues & Monotonic Stack", "Solve Next Greater Element, Valid Parentheses, and Min Stack"),
        new TopicStep("Linked Lists & Fast/Slow Pointers", "Implement list reversal, cycle detection, and LRU cache"),
        new TopicStep("Binary Search & Search on Answer", "Solve rotated array search and allocation optimization"),
        new TopicStep("Binary Trees & BST Traversals", "Practice BFS level order, LCA, and diameter problems"),
        new TopicStep("Heaps, Priority Queues & Top-K", "Solve Kth largest, merge K lists, and median finder"),
        new TopicStep("Graphs: BFS, DFS & Shortest Paths", "Implement topological sort, cycle detection, and Dijkstra"),
        new TopicStep("Dynamic Programming (1D & 2D)", "Solve Climbing Stairs, House Robber, LCS, and Knapsack"),
        new TopicStep("Tries, Union-Find & Timed Contest", "Complete 1 timed 4-problem coding mock contest")
    );

    private static final List<TopicStep> FRONTEND_CURRICULUM = List.of(
        new TopicStep("Semantic HTML & Modern CSS Layout", "Build responsive Grid & Flexbox layouts without overflow"),
        new TopicStep("JavaScript Core: Closures & Prototypes", "Practice lexical scoping, this-binding, and prototypes"),
        new TopicStep("Async JS, Promises & Fetch APIs", "Handle race conditions, debouncing, and API error states cleanly"),
        new TopicStep("DOM Performance, Accessibility & Keyboard Nav", "Implement ARIA labels, focus trapping, and keyboard shortcuts"),
        new TopicStep("State Management & Component Architecture", "Refactor reusable UI helpers and optimistic state updates"),
        new TopicStep("Testing, Performance & Final UI Polish", "Audit responsiveness, loading skeletons, and edge cases")
    );

    private final StudyPlanRepository planRepository;
    private final StudyPlanItemRepository itemRepository;
    private final UserRepository userRepository;
    private final TaskService taskService;
    private final ActivityLogService activityLogService;

    public AiAssistantServiceImpl(
        StudyPlanRepository planRepository,
        StudyPlanItemRepository itemRepository,
        UserRepository userRepository,
        TaskService taskService,
        ActivityLogService activityLogService
    ) {
        this.planRepository = planRepository;
        this.itemRepository = itemRepository;
        this.userRepository = userRepository;
        this.taskService = taskService;
        this.activityLogService = activityLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudyPlanResponse> getUserPlans(Long userId) {
        return planRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    @Transactional
    public StudyPlanResponse generatePlan(Long userId, StudyPlanRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String prompt = request.goalPrompt().trim();
        int durationDays = resolveDurationDays(prompt, request.durationDays());
        int dailyHours = request.dailyHours() != null ? request.dailyHours() : 2;
        String track = detectTrack(prompt);
        List<TopicStep> curriculum = selectCurriculum(track, prompt);

        StudyPlan plan = new StudyPlan();
        plan.setUser(user);
        plan.setGoalPrompt(prompt);
        plan.setTopic(track);
        plan.setTitle(track + " (" + durationDays + "-Day Plan)");
        plan.setDurationDays(durationDays);
        plan.setDailyHours(dailyHours);

        LocalDate startDate = LocalDate.now();
        int focusMinutes = dailyHours * 60;
        List<StudyPlanItem> items = new ArrayList<>();

        for (int day = 1; day <= durationDays; day++) {
            int idx = (int) Math.floor(((double) (day - 1) / durationDays) * curriculum.size());
            if (idx >= curriculum.size()) idx = curriculum.size() - 1;
            TopicStep base = curriculum.get(idx);

            StudyPlanItem item = new StudyPlanItem();
            item.setPlan(plan);
            item.setDayNumber(day);
            item.setTargetDate(startDate.plusDays(day - 1L));
            item.setTopic("Day " + day + ": " + base.topic());
            item.setDailyTask(base.dailyTask());
            item.setFocusMinutes(focusMinutes);
            item.setCompleted(false);
            items.add(item);
        }
        plan.setItems(items);

        StudyPlan saved = planRepository.save(plan);
        activityLogService.log(user, null, ActivityAction.CREATED, "STUDY_PLAN", "Generated AI study plan '" + saved.getTitle() + "'");
        log.info("Generated AI study plan id={} title='{}' days={} userId={}", saved.getId(), saved.getTitle(), durationDays, userId);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public StudyPlanResponse toggleItem(Long userId, Long planId, Long itemId) {
        StudyPlan plan = planRepository.findByIdAndUserId(planId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        StudyPlanItem item = itemRepository.findByIdAndPlanId(itemId, planId)
            .orElseThrow(() -> new ResourceNotFoundException("Study plan item not found."));
        item.setCompleted(!item.isCompleted());
        itemRepository.save(item);
        return toResponse(plan);
    }

    @Override
    @Transactional
    public StudyPlanResponse syncPlanToTasks(Long userId, Long planId) {
        StudyPlan plan = planRepository.findByIdAndUserId(planId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));

        int createdCount = 0;
        for (StudyPlanItem item : plan.getItems()) {
            if (item.getSyncedTaskId() != null) {
                continue;
            }
            TaskRequest taskReq = new TaskRequest(
                "[" + plan.getTopic() + "] " + item.getTopic(),
                item.getDailyTask() + " (Target focus: " + item.getFocusMinutes() + "m)",
                null,
                item.getDayNumber() <= 3 ? TaskPriority.HIGH : TaskPriority.MEDIUM,
                item.isCompleted() ? TaskStatus.COMPLETED : TaskStatus.PENDING,
                item.getTargetDate(),
                item.getTargetDate(),
                null,
                null,
                "Generated from AI Plan: " + plan.getGoalPrompt(),
                RecurrenceType.NONE,
                1,
                null,
                item.getDayNumber()
            );
            TaskResponse created = taskService.create(userId, taskReq);
            item.setSyncedTaskId(created.id());
            createdCount++;
        }

        if (createdCount > 0) {
            planRepository.save(plan);
            log.info("Synced {} study plan items into tasks for planId={} userId={}", createdCount, planId, userId);
        }
        return toResponse(plan);
    }

    @Override
    @Transactional
    public void deletePlan(Long userId, Long planId) {
        StudyPlan plan = planRepository.findByIdAndUserId(planId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        planRepository.delete(plan);
    }

    int resolveDurationDays(String prompt, Integer overrideDays) {
        if (overrideDays != null) {
            return Math.max(3, Math.min(60, overrideDays));
        }
        Matcher matcher = DURATION_DAYS_PATTERN.matcher(prompt);
        if (matcher.find()) {
            int num = Integer.parseInt(matcher.group(1));
            String unit = matcher.group(2).toLowerCase(Locale.ROOT);
            int days = unit.startsWith("week") ? num * 7 : num;
            return Math.max(3, Math.min(60, days));
        }
        return 14;
    }

    private String detectTrack(String prompt) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        if (lower.contains("java") || lower.contains("spring") || lower.contains("backend")) {
            return "Java & Spring Interview";
        }
        if (lower.contains("dsa") || lower.contains("algorithm") || lower.contains("leetcode") || lower.contains("coding interview")) {
            return "DSA & Coding Prep";
        }
        if (lower.contains("frontend") || lower.contains("react") || lower.contains("javascript") || lower.contains("css")) {
            return "Frontend Mastery";
        }
        return "Focused Mastery";
    }

    private List<TopicStep> selectCurriculum(String track, String prompt) {
        if ("Java & Spring Interview".equals(track)) {
            return JAVA_CURRICULUM;
        }
        if ("DSA & Coding Prep".equals(track)) {
            return DSA_CURRICULUM;
        }
        if ("Frontend Mastery".equals(track)) {
            return FRONTEND_CURRICULUM;
        }
        String cleanGoal = prompt.length() > 60 ? prompt.substring(0, 60) + "..." : prompt;
        return List.of(
            new TopicStep("Goal Breakdown & Core Concepts", "Map key milestones and foundation concepts for: " + cleanGoal),
            new TopicStep("Deep Study & Annotated Notes", "Study core principles and summarize key takeaways"),
            new TopicStep("Guided Hands-On Practice", "Apply concepts through practical exercises"),
            new TopicStep("Applied Mini-Project / Drills", "Build or solve real-world scenarios without hints"),
            new TopicStep("Mock Assessment & Gap Analysis", "Test yourself under time constraints and log weak spots"),
            new TopicStep("Final Revision & Readiness Check", "Review notes, flashcards, and complete target checklist")
        );
    }

    private StudyPlanResponse toResponse(StudyPlan plan) {
        List<StudyPlanItemResponse> itemDtos = plan.getItems().stream()
            .map(i -> new StudyPlanItemResponse(
                i.getId(),
                i.getDayNumber(),
                i.getTargetDate(),
                i.getTopic(),
                i.getDailyTask(),
                i.getFocusMinutes(),
                i.isCompleted(),
                i.getSyncedTaskId()
            ))
            .toList();
        int total = itemDtos.size();
        int done = (int) itemDtos.stream().filter(StudyPlanItemResponse::completed).count();
        int pct = total == 0 ? 0 : (int) Math.round((done * 100.0) / total);

        return new StudyPlanResponse(
            plan.getId(),
            plan.getGoalPrompt(),
            plan.getTitle(),
            plan.getTopic(),
            plan.getDurationDays(),
            plan.getDailyHours(),
            done,
            total,
            pct,
            plan.getCreatedAt(),
            itemDtos
        );
    }
}
