package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessoryCalculator;
import com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint;
import com.murphypotato.simmc.travelhunter.domain.AccessoryLibrary;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessoryScore;
import com.murphypotato.simmc.travelhunter.domain.AccessoryScorer;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.LoadoutAnalysis;
import com.murphypotato.simmc.travelhunter.domain.LoadoutResult;
import com.murphypotato.simmc.travelhunter.domain.LoadoutScore;
import com.murphypotato.simmc.travelhunter.domain.PlanVariant;
import com.murphypotato.simmc.travelhunter.domain.StabilityProfile;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import com.murphypotato.simmc.travelhunter.parser.ParseResult;
import com.murphypotato.simmc.travelhunter.parser.TooltipParser;
import com.murphypotato.simmc.travelhunter.storage.AccessoryStorage;
import com.murphypotato.simmc.travelhunter.storage.AccessoryStore;
import com.murphypotato.simmc.travelhunter.storage.StorageLoadResult;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ClientAccessoryController implements AutoCloseable {
    public static final String DATA_DIRECTORY = "simmc-travel-hunter-accessory-tool";
    public static final String DATA_FILE = "accessories-v5-fabric.json";

    private final MinecraftClient client;
    private final TooltipParser parser = new TooltipParser();
    private final AccessoryStorage storage;
    private final AccessoryLibrary library;
    private final ContainerSourceRegistry sourceRegistry = new ContainerSourceRegistry();
    private final List<ReviewEntry> reviewQueue = new ArrayList<>();
    private final Map<String, ItemStack> transientStacks = new HashMap<>();
    private final Map<String, String> transientSourceTitles = new HashMap<>();
    private final Map<String, String> transientSourceGroups = new HashMap<>();
    private final Map<String, LinkedHashSet<String>> discoveredSourceGroups = new LinkedHashMap<>();
    private final EnumMap<WeaponMode, LoadoutAnalysis> analyses = new EnumMap<>(WeaponMode.class);
    private final EnumMap<WeaponMode, Map<String, AccessoryScore>> scores = new EnumMap<>(WeaponMode.class);
    private final EnumMap<WeaponMode, Map<PlanVariant, LoadoutScore>> loadoutScores = new EnumMap<>(WeaponMode.class);
    private final EnumMap<WeaponMode, List<String>> changeLogs = new EnumMap<>(WeaponMode.class);
    private final ExecutorService calculationExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "travel-hunter-loadout-calculator");
        thread.setDaemon(true);
        return thread;
    });

    private List<CapturedStack> capturedContainer = List.of();
    private boolean capturedContainerAvailable;
    private boolean alwaysReview;
    private boolean calculating;
    private boolean plansDirty = true;
    private boolean storageCorrupted;
    private String storageError = "";
    private String status = "等待扫描饰品";
    private long calculationGeneration;
    private Runnable guidanceInvalidator = () -> { };

    public ClientAccessoryController(MinecraftClient client) {
        this.client = client;
        Path file = FabricLoader.getInstance().getConfigDir().resolve(DATA_DIRECTORY).resolve(DATA_FILE);
        this.storage = new AccessoryStorage(file);
        StorageLoadResult loaded = storage.load();
        this.library = new AccessoryLibrary(loaded.store().accessories());
        this.alwaysReview = loaded.store().settings().alwaysReview();
        this.storageCorrupted = loaded.corrupted();
        this.storageError = loaded.error();
        if (storageCorrupted) status = "饰品库损坏，自动保存已锁定";
        else if (!library.items().isEmpty()) status = "已恢复 " + library.items().size() + " 件饰品";
    }

    public List<AccessoryRecord> accessories() {
        return library.items();
    }

    public List<ReviewEntry> reviewQueue() {
        return List.copyOf(reviewQueue);
    }

    public boolean alwaysReview() {
        return alwaysReview;
    }

    public boolean calculating() {
        return calculating;
    }

    public boolean plansDirty() {
        return plansDirty;
    }

    public boolean storageCorrupted() {
        return storageCorrupted;
    }

    public String storageError() {
        return storageError;
    }

    public String status() {
        return status;
    }

    public Path storageFile() {
        return storage.file();
    }

    public boolean hasCapturedContainer() {
        return capturedContainerAvailable;
    }

    public int capturedContainerSize() {
        return capturedContainer.size();
    }

    public Optional<LoadoutResult> loadout(WeaponMode weapon) {
        return analysis(weapon).map(LoadoutAnalysis::expected);
    }

    public Optional<LoadoutResult> loadout(WeaponMode weapon, PlanVariant variant) {
        return analysis(weapon).map(value -> value.result(variant));
    }

    public Optional<LoadoutAnalysis> analysis(WeaponMode weapon) {
        return Optional.ofNullable(analyses.get(weapon));
    }

    public Optional<StabilityProfile> stability(WeaponMode weapon, PlanVariant variant) {
        return analysis(weapon).map(value -> value.stability(variant));
    }

    public Optional<AccessoryScore> score(AccessoryRecord accessory, WeaponMode weapon) {
        return Optional.ofNullable(scores.getOrDefault(weapon, Map.of()).get(accessory.id()));
    }

    public boolean scoresReady() {
        return !plansDirty && scores.size() == WeaponMode.values().length
            && loadoutScores.size() == WeaponMode.values().length;
    }

    public Optional<LoadoutScore> loadoutScore(WeaponMode weapon, PlanVariant variant) {
        return Optional.ofNullable(loadoutScores.getOrDefault(weapon, Map.of()).get(variant));
    }

    public List<String> changeLog(WeaponMode weapon) {
        return changeLogs.getOrDefault(weapon, List.of());
    }

    public boolean selectedBy(AccessoryRecord accessory, WeaponMode weapon) {
        return selectedBy(accessory, weapon, PlanVariant.EXPECTED);
    }

    public boolean selectedBy(AccessoryRecord accessory, WeaponMode weapon, PlanVariant variant) {
        LoadoutResult result = loadout(weapon, variant).orElse(null);
        return result != null && result.accessories().values().stream().anyMatch(item -> item.id().equals(accessory.id()));
    }

    public ItemStack displayStack(AccessoryRecord accessory) {
        ItemStack transientStack = transientStacks.get(accessory.id());
        if (transientStack != null && !transientStack.isEmpty()) return transientStack.copy();
        Identifier id = Identifier.tryParse(accessory.itemId());
        if (id == null) return ItemStack.EMPTY;
        Item item = Registries.ITEM.get(id);
        return item == null ? ItemStack.EMPTY : item.getDefaultStack();
    }

    public String sourceLabel(AccessoryRecord accessory) {
        if (accessory.isBlank()) return "未上传该部位，使用空白占位";
        String title = safeSourceText(
            transientSourceTitles.getOrDefault(accessory.id(), accessory.source().containerTitle()),
            accessory.source().kind().equals("inventory") ? "玩家物品栏" : "历史容器"
        );
        String slot = safeSourceText(accessory.source().slotLabel(), "槽位 " + accessory.source().slotIndex());
        return title + " · " + slot;
    }

    public String sourceGroupLabel(AccessoryRecord accessory) {
        if (accessory.isBlank()) return "空白部位";
        return safeSourceText(
            transientSourceGroups.getOrDefault(accessory.id(), accessory.source().containerTitle()),
            accessory.source().kind().equals("inventory") ? "玩家物品栏" : "历史容器"
        );
    }

    public void setGuidanceInvalidator(Runnable invalidator) {
        guidanceInvalidator = invalidator == null ? () -> { } : invalidator;
    }

    public Map<String, Set<String>> guidanceSources(LoadoutResult loadout) {
        LinkedHashMap<String, LinkedHashSet<String>> result = new LinkedHashMap<>();
        discoveredSourceGroups.forEach((fingerprint, sources) ->
            result.put(fingerprint, new LinkedHashSet<>(sources))
        );
        if (loadout != null) {
            for (AccessoryRecord accessory : loadout.accessories().values()) {
                if (accessory.isBlank()) continue;
                String source = SourceTextSanitizer.sanitize(sourceGroupLabel(accessory));
                if (!source.isBlank()) {
                    result.computeIfAbsent(accessory.fingerprint(), ignored -> new LinkedHashSet<>()).add(source);
                }
            }
        }
        LinkedHashMap<String, Set<String>> copy = new LinkedHashMap<>();
        result.forEach((fingerprint, sources) ->
            copy.put(fingerprint, Collections.unmodifiableSet(new LinkedHashSet<>(sources)))
        );
        return Collections.unmodifiableMap(copy);
    }

    public Optional<String> fingerprint(ItemStack stack) {
        if (stack == null || stack.isEmpty() || client.player == null || client.world == null) return Optional.empty();
        try {
            List<String> lines = stack.getTooltip(
                Item.TooltipContext.create(client.world), client.player, TooltipType.BASIC
            ).stream().map(Text::getString).toList();
            if (!TooltipParser.mayBeAccessory(lines)) return Optional.empty();
            String itemId = Registries.ITEM.getId(stack.getItem()).toString();
            AccessorySource source = new AccessorySource("highlight", "当前页面", -1, "当前槽位");
            return Optional.of(parser.parse(lines, itemId, source, false).accessory().fingerprint());
        } catch (RuntimeException error) {
            return Optional.empty();
        }
    }

    public void setAlwaysReview(boolean value) {
        alwaysReview = value;
        persist("已更新复核设置");
    }

    public ScanSummary scanInventory() {
        if (client.player == null || client.world == null) {
            status = "进入世界后才能扫描物品栏";
            return new ScanSummary(0, 0, 0, 0);
        }
        return scan(captureInventoryStacks());
    }

    public void captureContainer(HandledScreen<?> screen) {
        if (client.player == null) return;
        PlayerInventory playerInventory = client.player.getInventory();
        ContainerSourceRegistry.PageSource pageSource = resolvePageSource(screen);
        List<CapturedStack> captured = new ArrayList<>();
        for (Slot slot : screen.getScreenHandler().slots) {
            if (slot.inventory == playerInventory || !slot.isEnabled() || !slot.hasStack()) continue;
            captured.add(new CapturedStack(
                slot.getStack(),
                new AccessorySource("container", pageSource.persistedTitle(), slot.id, "槽位 " + slot.id),
                pageSource.displayTitle(),
                pageSource.displayTitle()
            ));
        }
        capturedContainer = List.copyOf(captured);
        capturedContainerAvailable = true;
    }

    public ScanSummary scanCapturedContainer() {
        if (!capturedContainerAvailable) {
            status = "当前没有已捕获的容器物品";
            return new ScanSummary(0, 0, 0, 0);
        }
        List<CapturedStack> combined = new ArrayList<>(capturedContainer);
        combined.addAll(captureInventoryStacks());
        return scan(combined);
    }

    public ContainerSourceRegistry.PageSource resolvePageSource(HandledScreen<?> screen) {
        if (screen instanceof InventoryScreen) {
            return new ContainerSourceRegistry.PageSource("玩家物品栏", "玩家物品栏", true);
        }
        List<PresetSourceDetector.Control> controls = new ArrayList<>();
        PlayerInventory playerInventory = client.player == null ? null : client.player.getInventory();
        for (Slot slot : screen.getScreenHandler().slots) {
            if (slot.inventory == playerInventory || !slot.isEnabled() || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            controls.add(new PresetSourceDetector.Control(
                Registries.ITEM.getId(stack.getItem()).toString(),
                stack.getName().getString()
            ));
        }
        return sourceRegistry.resolve(
            screen.getScreenHandler(),
            screen.getTitle().getString(),
            controls
        );
    }

    public String sourceGroupForSlot(HandledScreen<?> screen, Slot slot) {
        if (client.player != null && slot.inventory == client.player.getInventory()) return "玩家物品栏";
        return resolvePageSource(screen).displayTitle();
    }

    public void resetClientSession() {
        capturedContainer = List.of();
        capturedContainerAvailable = false;
        transientStacks.clear();
        transientSourceTitles.clear();
        transientSourceGroups.clear();
        discoveredSourceGroups.clear();
        sourceRegistry.clear();
    }

    public void confirmReview(String reviewId, AccessoryRecord edited) {
        ReviewEntry entry = findReview(reviewId).orElse(null);
        if (entry == null) return;
        AccessoryRecord normalized = edited.withIdentity(edited.id(), AccessoryFingerprint.compute(edited));
        AccessoryLibrary.UpsertResult result = library.upsertScanned(normalized);
        String pendingId = entry.result().accessory().id();
        ItemStack stack = transientStacks.remove(pendingId);
        String displayTitle = transientSourceTitles.remove(pendingId);
        String sourceGroup = transientSourceGroups.remove(pendingId);
        if (stack != null) transientStacks.put(result.accessory().id(), stack);
        if (displayTitle != null) transientSourceTitles.put(result.accessory().id(), displayTitle);
        if (sourceGroup != null) transientSourceGroups.put(result.accessory().id(), sourceGroup);
        if (sourceGroup != null) recordDiscoveredSource(result.accessory().fingerprint(), sourceGroup);
        reviewQueue.removeIf(review -> review.id().equals(reviewId));
        switch (result.disposition()) {
            case ADDED -> {
                markPlansDirty();
                persist("已确认并入库：" + result.accessory().name());
            }
            case SOURCE_ENRICHED -> persist("饰品已在库内，已补充来源：" + result.accessory().name());
            case UNCHANGED -> status = "饰品已在库内，已移除待复核项：" + result.accessory().name();
        }
    }

    public void discardReview(String reviewId) {
        findReview(reviewId).ifPresent(entry -> {
            String pendingId = entry.result().accessory().id();
            transientStacks.remove(pendingId);
            transientSourceTitles.remove(pendingId);
            transientSourceGroups.remove(pendingId);
        });
        reviewQueue.removeIf(review -> review.id().equals(reviewId));
        status = "已丢弃待复核记录";
    }

    public Optional<ReviewEntry> findReview(String id) {
        return reviewQueue.stream().filter(review -> review.id().equals(id)).findFirst();
    }

    public Optional<AccessoryRecord> findAccessory(String id) {
        return library.find(id);
    }

    public void updateAccessory(AccessoryRecord edited) {
        if (!library.update(edited)) return;
        markPlansDirty();
        persist("已保存饰品修改");
    }

    public void deleteAccessory(String id) {
        if (!library.remove(id)) return;
        transientStacks.remove(id);
        transientSourceTitles.remove(id);
        transientSourceGroups.remove(id);
        markPlansDirty();
        persist("已删除饰品");
    }

    public void clearAll() {
        library.clear();
        reviewQueue.clear();
        transientStacks.clear();
        transientSourceTitles.clear();
        transientSourceGroups.clear();
        analyses.clear();
        scores.clear();
        loadoutScores.clear();
        changeLogs.clear();
        markPlansDirty();
        persist("已清空待选饰品库和复核队列");
    }

    public void resetCorruptStorage() {
        try {
            Path backup = storage.backupCorruptAndReset();
            library.clear();
            reviewQueue.clear();
            transientStacks.clear();
            transientSourceTitles.clear();
            transientSourceGroups.clear();
            analyses.clear();
            scores.clear();
            loadoutScores.clear();
            changeLogs.clear();
            alwaysReview = false;
            markPlansDirty();
            storageCorrupted = false;
            storageError = "";
            status = "损坏文件已备份为 " + backup.getFileName();
        } catch (IOException error) {
            status = "重建失败：" + safeMessage(error);
        }
    }

    public void calculateAsync() {
        if (calculating) return;
        guidanceInvalidator.run();
        List<AccessoryRecord> snapshot = library.items();
        long generation = ++calculationGeneration;
        calculating = true;
        status = "正在后台计算剑套和弓套";
        calculationExecutor.submit(() -> {
            try {
                LoadoutAnalysis bow = AccessoryCalculator.analyze(snapshot, WeaponMode.BOW);
                LoadoutAnalysis sword = AccessoryCalculator.analyze(snapshot, WeaponMode.SWORD);
                Map<String, AccessoryScore> bowScores = AccessoryScorer.scorePool(snapshot, bow.expected(), WeaponMode.BOW);
                Map<String, AccessoryScore> swordScores = AccessoryScorer.scorePool(snapshot, sword.expected(), WeaponMode.SWORD);
                Map<PlanVariant, LoadoutScore> bowLoadoutScores = scoreLoadoutVariants(bow, WeaponMode.BOW);
                Map<PlanVariant, LoadoutScore> swordLoadoutScores = scoreLoadoutVariants(sword, WeaponMode.SWORD);
                client.execute(() -> applyCalculation(
                    generation, bow, sword, bowScores, swordScores, bowLoadoutScores, swordLoadoutScores
                ));
            } catch (RuntimeException error) {
                client.execute(() -> applyCalculationFailure(generation, error));
            }
        });
    }

    private ScanSummary scan(List<CapturedStack> stacks) {
        if (client.player == null || client.world == null) return new ScanSummary(0, 0, 0, 0);
        int matched = 0;
        int added = 0;
        int existing = 0;
        int review = 0;
        int failed = 0;
        boolean sourceEnriched = false;
        for (CapturedStack captured : stacks) {
            try {
                List<String> lines = captured.stack()
                    .getTooltip(Item.TooltipContext.create(client.world), client.player, TooltipType.BASIC)
                    .stream()
                    .map(Text::getString)
                    .toList();
                if (!TooltipParser.mayBeAccessory(lines)) continue;
                matched++;
                String itemId = Registries.ITEM.getId(captured.stack().getItem()).toString();
                ParseResult parsed = parser.parse(lines, itemId, captured.source(), alwaysReview);
                if (parsed.accepted()) {
                    removeMatchingReviews(parsed.accessory());
                    AccessoryLibrary.UpsertResult result = library.upsertScanned(parsed.accessory());
                    transientStacks.put(result.accessory().id(), captured.stack().copy());
                    transientSourceTitles.put(result.accessory().id(), captured.displayContainerTitle());
                    transientSourceGroups.put(result.accessory().id(), captured.sourceGroupLabel());
                    recordDiscoveredSource(result.accessory().fingerprint(), captured.sourceGroupLabel());
                    switch (result.disposition()) {
                        case ADDED -> added++;
                        case SOURCE_ENRICHED -> {
                            existing++;
                            sourceEnriched = true;
                        }
                        case UNCHANGED -> existing++;
                    }
                } else {
                    putReview(parsed, captured);
                    review++;
                }
            } catch (RuntimeException error) {
                failed++;
            }
        }
        ScanSummary scanSummary = new ScanSummary(matched, added, existing, review);
        String summary = scanSummary.message() + (failed > 0 ? "，读取失败 " + failed + " 件" : "");
        if (added > 0) {
            markPlansDirty();
        }
        if (added > 0 || sourceEnriched) {
            if (!persist(null)) {
                status = status + "；" + summary;
                return new ScanSummary(matched, added, existing, review);
            }
        }
        status = storageCorrupted ? "饰品库损坏，自动保存已锁定；" + summary : summary;
        return new ScanSummary(matched, added, existing, review);
    }

    private List<CapturedStack> captureInventoryStacks() {
        if (client.player == null) return List.of();
        PlayerInventory inventory = client.player.getInventory();
        List<CapturedStack> stacks = new ArrayList<>();
        for (int index = 0; index < inventory.size(); index++) {
            ItemStack stack = inventory.getStack(index);
            if (stack.isEmpty()) continue;
            stacks.add(new CapturedStack(
                stack,
                new AccessorySource("inventory", "玩家物品栏", index, inventorySlotLabel(index)),
                "玩家物品栏",
                "玩家物品栏"
            ));
        }
        return stacks;
    }

    private void recordDiscoveredSource(String fingerprint, String sourceGroup) {
        String clean = SourceTextSanitizer.sanitize(sourceGroup);
        if (fingerprint == null || fingerprint.isBlank() || clean.isBlank()) return;
        discoveredSourceGroups.computeIfAbsent(fingerprint, ignored -> new LinkedHashSet<>()).add(clean);
    }

    private void putReview(ParseResult parsed, CapturedStack captured) {
        for (int index = 0; index < reviewQueue.size(); index++) {
            ReviewEntry existing = reviewQueue.get(index);
            AccessoryRecord old = existing.result().accessory();
            AccessoryRecord next = parsed.accessory();
            if (old.fingerprint().equals(next.fingerprint())
                && old.source().stableKey().equals(next.source().stableKey())) {
                AccessoryRecord retained = next.withIdentity(old.id(), next.fingerprint());
                ParseResult refreshed = new ParseResult(
                    retained,
                    parsed.state(),
                    parsed.detectedLevel(),
                    parsed.allowedAffixCount(),
                    parsed.reasons(),
                    parsed.rawLines(),
                    parsed.suspiciousLines()
                );
                reviewQueue.set(index, new ReviewEntry(existing.id(), refreshed));
                transientStacks.put(retained.id(), captured.stack().copy());
                transientSourceTitles.put(retained.id(), captured.displayContainerTitle());
                transientSourceGroups.put(retained.id(), captured.sourceGroupLabel());
                return;
            }
        }
        String reviewId = UUID.randomUUID().toString();
        reviewQueue.add(new ReviewEntry(reviewId, parsed));
        transientStacks.put(parsed.accessory().id(), captured.stack().copy());
        transientSourceTitles.put(parsed.accessory().id(), captured.displayContainerTitle());
        transientSourceGroups.put(parsed.accessory().id(), captured.sourceGroupLabel());
    }

    private void removeMatchingReviews(AccessoryRecord accepted) {
        reviewQueue.removeIf(review -> {
            AccessoryRecord pending = review.result().accessory();
            boolean matches = pending.fingerprint().equals(accepted.fingerprint())
                && pending.source().stableKey().equals(accepted.source().stableKey());
            if (matches) {
                transientStacks.remove(pending.id());
                transientSourceTitles.remove(pending.id());
                transientSourceGroups.remove(pending.id());
            }
            return matches;
        });
    }

    private void applyCalculation(
        long generation,
        LoadoutAnalysis bow,
        LoadoutAnalysis sword,
        Map<String, AccessoryScore> bowScores,
        Map<String, AccessoryScore> swordScores,
        Map<PlanVariant, LoadoutScore> bowLoadoutScores,
        Map<PlanVariant, LoadoutScore> swordLoadoutScores
    ) {
        if (generation != calculationGeneration) return;
        EnumMap<WeaponMode, LoadoutAnalysis> previous = new EnumMap<>(analyses);
        analyses.put(WeaponMode.BOW, bow);
        analyses.put(WeaponMode.SWORD, sword);
        scores.put(WeaponMode.BOW, Map.copyOf(bowScores));
        scores.put(WeaponMode.SWORD, Map.copyOf(swordScores));
        loadoutScores.put(WeaponMode.BOW, Map.copyOf(bowLoadoutScores));
        loadoutScores.put(WeaponMode.SWORD, Map.copyOf(swordLoadoutScores));
        changeLogs.put(WeaponMode.BOW, buildChangeLog(previous.containsKey(WeaponMode.BOW) ? previous.get(WeaponMode.BOW).expected() : null, bow.expected()));
        changeLogs.put(WeaponMode.SWORD, buildChangeLog(previous.containsKey(WeaponMode.SWORD) ? previous.get(WeaponMode.SWORD).expected() : null, sword.expected()));
        calculating = false;
        plansDirty = false;
        status = "计算完成：弓套 " + format(bow.expected().breakdown().expected())
            + "，剑套 " + format(sword.expected().breakdown().expected());
    }

    private void applyCalculationFailure(long generation, RuntimeException error) {
        if (generation != calculationGeneration) return;
        calculating = false;
        plansDirty = true;
        status = "计算失败：" + safeMessage(error);
    }

    private List<String> buildChangeLog(LoadoutResult previous, LoadoutResult current) {
        if (previous == null) return List.of("首次生成方案");
        List<String> changes = new ArrayList<>();
        for (AccessorySlot slot : AccessorySlot.values()) {
            AccessoryRecord old = previous.accessories().get(slot);
            AccessoryRecord next = current.accessories().get(slot);
            if (!old.id().equals(next.id())) {
                changes.add(slot.label() + "：" + changeLabel(old) + " -> " + changeLabel(next));
            }
        }
        return changes.isEmpty() ? List.of("本次方案没有变化") : List.copyOf(changes);
    }

    private String changeLabel(AccessoryRecord accessory) {
        if (accessory.isBlank()) return accessory.name();
        return accessory.name() + " [" + sourceLabel(accessory) + "]";
    }

    private void markPlansDirty() {
        plansDirty = true;
        calculationGeneration++;
        calculating = false;
        guidanceInvalidator.run();
    }

    private static Map<PlanVariant, LoadoutScore> scoreLoadoutVariants(LoadoutAnalysis analysis, WeaponMode weapon) {
        EnumMap<PlanVariant, LoadoutScore> result = new EnumMap<>(PlanVariant.class);
        result.put(PlanVariant.EXPECTED, AccessoryScorer.scoreLoadout(analysis.expected(), weapon));
        analysis.stable().ifPresent(loadout -> result.put(
            PlanVariant.STABLE,
            AccessoryScorer.scoreLoadout(loadout, weapon)
        ));
        return Map.copyOf(result);
    }

    private boolean persist(String successStatus) {
        if (storageCorrupted) {
            status = "饰品库损坏，自动保存已锁定";
            return false;
        }
        try {
            storage.save(new AccessoryStore.Settings(alwaysReview), library.items());
            if (successStatus != null) status = successStatus;
            return true;
        } catch (IOException error) {
            status = "保存失败：" + safeMessage(error);
            return false;
        }
    }

    private static String inventorySlotLabel(int index) {
        if (index < 9) return "快捷栏 " + (index + 1);
        if (index < 36) return "物品栏 " + (index - 8);
        if (index == 40) return "副手";
        return "装备槽位 " + (index - 35);
    }

    private static String safeMessage(Exception error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }

    private static String safeSourceText(String value, String fallback) {
        String sanitized = SourceTextSanitizer.sanitize(value);
        return sanitized.isBlank() ? fallback : sanitized;
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.3f", value);
    }

    @Override
    public void close() {
        calculationGeneration++;
        calculating = false;
        guidanceInvalidator.run();
        calculationExecutor.shutdownNow();
    }

    public record ScanSummary(int matched, int added, int existing, int needsReview) {
        public String message() {
            return "识别 " + matched + " 件：新增 " + added + " 件，库内已有 " + existing
                + " 件，待复核 " + needsReview + " 件";
        }
    }
}
