package app.sickduck60.extension.reddit;

import app.sickduck60.extension.shared.Logger;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime extension for adding a Media Type sort/filter option to Reddit Search -> Media.
 *
 * <p>All obfuscated Reddit class, field, and method names are supplied at patch time by patching
 * the {@code get*()} configuration methods below. Built strictly against Android API 26.
 */
@SuppressWarnings({"unused", "WeakerAccess"})
public final class MediaSortExtension {

    public static final String MODIFIER_ID = "morphe_media_type";
    private static final String PANE_MEDIA = "media";

    public enum MediaType {
        ALL("all", "Media type", "All media", "Show all media posts", null),
        VIDEO("video", "Videos", "Videos", "Video posts", "Video"),
        GIF("gif", "GIFs", "GIFs", "Animated GIFs", "Gif"),
        ALBUM("album", "Albums", "Albums", "Galleries & multi-image posts", "Gallery"),
        IMAGE("image", "Images", "Images", "Single image posts", "Image");

        final String id;
        final String chipLabel;
        final String optionTitle;
        final String optionSubtitle;
        final String filterPostTypeName;

        MediaType(
                String id,
                String chipLabel,
                String optionTitle,
                String optionSubtitle,
                String filterPostTypeName
        ) {
            this.id = id;
            this.chipLabel = chipLabel;
            this.optionTitle = optionTitle;
            this.optionSubtitle = optionSubtitle;
            this.filterPostTypeName = filterPostTypeName;
        }

        static MediaType fromBehaviorId(String behaviorId) {
            if (behaviorId == null) {
                return ALL;
            }
            for (MediaType type : values()) {
                if (type.id.equals(behaviorId)) {
                    return type;
                }
            }
            return ALL;
        }
    }

    /**
     * Stores the selected MediaType per search controller instance so separate search screens
     * remain independent and are garbage-collected automatically.
     */
    private static final Map<Object, MediaType> CONTROLLER_SELECTION =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, EmptyPageFetchState> EMPTY_PAGE_STATES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final ConcurrentHashMap<String, MediaType> QUERY_SELECTION =
            new ConcurrentHashMap<>();
    private static final int MAX_EMPTY_PAGE_FETCHES = 7;
    private static final int MAX_REORDER_PAGE_FETCHES = 9;
    private static final int MIN_REORDER_MATCHES = 4;

    private static final class EmptyPageFetchState {
        int attempts;
        Object firstPageResult;
        final List<Object> accumulatedElements = new ArrayList<>();
    }

    private static final ConcurrentHashMap<String, Class<?>> CLASS_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Field> FIELD_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Method> METHOD_CACHE = new ConcurrentHashMap<>();

    private MediaSortExtension() {
    }

    // -------------------------------------------------------------------------
    // Patch-time configuration hooks (overwritten by Morphe patch instructions)
    // -------------------------------------------------------------------------

    public static boolean useReorderMode() {
        return false;
    }

    public static String getSearchDropdownClassName() {
        return "";
    }

    public static String getDropdownPresentationClassName() {
        return "";
    }

    public static String getDropdownOptionClassName() {
        return "";
    }

    public static String getFilterBehaviorClassName() {
        return "";
    }

    public static String getSearchNavigationTypeClassName() {
        return "com.reddit.search.domain.model.dynamicserp.BehaviorType$SearchFilterBehavior$SearchNavigationType";
    }

    public static String getTelemetryClassName() {
        return "";
    }

    public static String getTrackingContextClassName() {
        return "";
    }

    public static String getBehaviorTelemetryFieldName() {
        return "";
    }

    public static String getModifierEventIdFieldName() {
        return "";
    }

    public static String getModifierEventBehaviorIdFieldName() {
        return "";
    }

    public static String getModifierIdGetterName() {
        return "";
    }

    public static String getModifierBehaviorsGetterName() {
        return "";
    }

    public static String getResponseMetadataFieldsOrder() {
        return "";
    }

    public static String getFilterValuesFieldsOrder() {
        return "";
    }

    public static String getResponseMetadataClassName() {
        return "";
    }

    public static String getResponseMetadataLocalModifiersFieldName() {
        return "";
    }

    public static String getImmutableListHelperClassName() {
        return "";
    }

    public static String getImmutableListHelperMethodName() {
        return "";
    }

    public static String getControllerGetValuesMethodName() {
        return "";
    }

    public static String getControllerSetValuesMethodName() {
        return "";
    }

    public static String getControllerGetMetadataFlowMethodName() {
        return "";
    }

    public static String getControllerSetMetadataMethodName() {
        return "";
    }

    public static String getDataSourceControllerFieldName() {
        return "";
    }

    public static String getViewModelControllerFieldName() {
        return "";
    }

    public static String getViewModelReloadMethodName() {
        return "";
    }

    public static String getFilterValuesPostTypesFieldName() {
        return "";
    }

    public static String getFilterValuesQueryFieldName() {
        return "";
    }

    public static String getFilterValuesPaneFieldName() {
        return "";
    }

    public static String getCachedRequestFilterValuesFieldName() {
        return "";
    }

    public static String getSmCacheHolderFieldName() {
        return "";
    }

    public static String getSmCacheMapFieldName() {
        return "";
    }

    public static String getFullBleedConfigParamsFieldName() {
        return "";
    }

    public static String getFullBleedParamsKeyFieldName() {
        return "";
    }

    public static String getOutcomeSuccessClassName() {
        return "";
    }

    public static String getOutcomeSuccessValueFieldName() {
        return "";
    }

    public static String getPageResultFeedElementsFieldName() {
        return "";
    }

    public static String getPageResultAfterIdFieldName() {
        return "";
    }

    public static String getMediaElementClassName() {
        return "";
    }

    public static String getMediaElementPostFieldName() {
        return "";
    }

    public static String getPostIsVideoGetterName() {
        return "";
    }

    public static String getPostHintGetterName() {
        return "";
    }

    public static String getPostUrlGetterName() {
        return "";
    }

    public static String getPostPreviewGetterName() {
        return "";
    }

    public static String getPostLinkMediaGetterName() {
        return "";
    }

    public static String getPostGalleryGetterName() {
        return "";
    }

    // -------------------------------------------------------------------------
    // Public Hooks Called from Patched Bytecode
    // -------------------------------------------------------------------------

    /**
     * Hooked before sending FilterValues into DynamicSearch on SingleContentSearchPagingDataSource.
     * In Filter mode, populates FilterValues.postTypes when pane == "media" and clears it on other
     * tabs so switching away from Media never leaks post_types into Posts/Comments.
     */
    public static Object applyFilterValuesForMedia(Object controller, Object filterValues) {
        if (controller == null || filterValues == null) {
            return filterValues;
        }
        try {
            String pane = (String) getFieldValue(filterValues, getFilterValuesPaneFieldName());
            MediaType selected = getSelected(controller);
            if (PANE_MEDIA.equals(pane)) {
                recordQuerySelection(filterValues, selected);
            }
            List<Object> desiredPostTypes = null;

            if (PANE_MEDIA.equals(pane) && !useReorderMode() && selected != MediaType.ALL) {
                Object filterPostTypeEnum = resolveFilterPostType(selected.filterPostTypeName);
                if (filterPostTypeEnum != null) {
                    desiredPostTypes = Collections.singletonList(filterPostTypeEnum);
                }
            }

            Object currentPostTypes = getFieldValue(filterValues, getFilterValuesPostTypesFieldName());
            if (desiredPostTypes == null && (currentPostTypes == null || (currentPostTypes instanceof Collection<?> && ((Collection<?>) currentPostTypes).isEmpty()))) {
                return filterValues;
            }

            Object updated = copyFilterValuesWithPostTypes(filterValues, desiredPostTypes);
            if (updated != null) {
                invokeMethod1(controller, getControllerSetValuesMethodName(), updated);
                return updated;
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "applyFilterValuesForMedia failure", ex);
        }
        return filterValues;
    }

    /**
     * Hooked right before FilterController updates ResponseMetadata in SingleContentSearchPagingDataSource.
     * Injects (or refreshes) the synthetic "Media type" SearchDropdown into localModifiers when
     * pane == "media".
     */
    public static Object onEmitResponseMetadata(Object controller, Object responseMetadata) {
        if (controller == null || responseMetadata == null) {
            return responseMetadata;
        }
        try {
            Object filterValues = invokeMethod0(controller, getControllerGetValuesMethodName());
            if (filterValues == null) {
                return responseMetadata;
            }
            String pane = (String) getFieldValue(filterValues, getFilterValuesPaneFieldName());
            if (!PANE_MEDIA.equals(pane)) {
                return responseMetadata;
            }

            MediaType selected = getSelected(controller);
            recordQuerySelection(filterValues, selected);
            Object localModifiersObj = getFieldValue(
                    responseMetadata,
                    getResponseMetadataLocalModifiersFieldName()
            );

            List<Object> existing = new ArrayList<>();
            Object sampleTelemetry = null;
            if (localModifiersObj instanceof Iterable<?>) {
                for (Object item : (Iterable<?>) localModifiersObj) {
                    if (item == null) {
                        continue;
                    }
                    if (MODIFIER_ID.equals(invokeMethod0Safe(item, getModifierIdGetterName()))) {
                        continue;
                    }
                    if (sampleTelemetry == null) {
                        sampleTelemetry = extractTelemetry(item);
                    }
                    existing.add(item);
                }
            }

            Object syntheticDropdown = createSyntheticDropdown(selected, sampleTelemetry);
            if (syntheticDropdown == null) {
                return responseMetadata;
            }
            existing.add(syntheticDropdown);

            Object immutableLocalModifiers = toImmutableList(existing);
            if (immutableLocalModifiers == null) {
                return responseMetadata;
            }

            Object cloned = copyResponseMetadataWithLocalModifiers(
                    responseMetadata,
                    immutableLocalModifiers
            );
            return cloned != null ? cloned : responseMetadata;
        } catch (Throwable ex) {
            Logger.printException(() -> "onEmitResponseMetadata failure", ex);
            return responseMetadata;
        }
    }

    /**
     * Multi-page empty-filter scanning now runs inside SingleContentSearchPagingDataSource.getPagedData
     * before this check, so any still-empty result should show Response.Empty cleanly (keeping modifier
     * chips visible) rather than stalling Paging on an infinite loading spinner.
     */
    public static boolean shouldTreatPageAsNonEmpty(Object controller, String nextCursor) {
        return false;
    }

    /**
     * Hooked right after getDynamicComponentsPage returns in SingleContentSearchPagingDataSource.getPagedData.
     * On the Media tab with an active MediaType filter/sort:
     * - Filter mode: fetches subsequent pages when filtering empties the current page while a
     *   nextCursor exists (up to MAX_EMPTY_PAGE_FETCHES extra pages) so Paging3 never stalls.
     * - Reorder mode (initial load only): if Page 1 contains fewer than MIN_REORDER_MATCHES
     *   matching items (for instance, video-only top results when sorting for GIFs or Albums),
     *   accumulates up to MAX_REORDER_PAGE_FETCHES pages and floats matching items ahead of
     *   non-matching ones.
     */
    public static boolean shouldFetchNextPageForEmptyFilter(
            Object controller,
            Object continuation,
            boolean origIsFirst,
            Object outcome
    ) {
        boolean reorderMode = useReorderMode();
        if (controller == null || continuation == null || outcome == null) {
            if (continuation != null) {
                EMPTY_PAGE_STATES.remove(continuation);
            }
            return false;
        }
        if (reorderMode && !origIsFirst) {
            EMPTY_PAGE_STATES.remove(continuation);
            return false;
        }
        try {
            Object filterValues = invokeMethod0(controller, getControllerGetValuesMethodName());
            if (filterValues == null) {
                EMPTY_PAGE_STATES.remove(continuation);
                return false;
            }
            String pane = (String) getFieldValue(filterValues, getFilterValuesPaneFieldName());
            MediaType selected = getSelected(controller);
            if (!PANE_MEDIA.equals(pane) || selected == MediaType.ALL) {
                EMPTY_PAGE_STATES.remove(continuation);
                return false;
            }

            String successClassName = getOutcomeSuccessClassName();
            if (successClassName.isEmpty() || !successClassName.equals(outcome.getClass().getName())) {
                EMPTY_PAGE_STATES.remove(continuation);
                return false;
            }

            String valueField = getOutcomeSuccessValueFieldName();
            Object pageResult = getFieldValue(outcome, valueField);
            if (pageResult == null) {
                EMPTY_PAGE_STATES.remove(continuation);
                return false;
            }

            String feedField = getPageResultFeedElementsFieldName();
            String cursorField = getPageResultAfterIdFieldName();
            Object feedObj = getFieldValue(pageResult, feedField);
            boolean isEmpty = !(feedObj instanceof Collection<?>) || ((Collection<?>) feedObj).isEmpty();
            String nextCursor = asString(getFieldValue(pageResult, cursorField));
            boolean hasNextCursor = nextCursor != null && !nextCursor.isEmpty();

            EmptyPageFetchState state = EMPTY_PAGE_STATES.get(continuation);
            if (state == null) {
                state = new EmptyPageFetchState();
                EMPTY_PAGE_STATES.put(continuation, state);
            }
            if (origIsFirst && state.attempts == 0) {
                state.firstPageResult = pageResult;
            }

            if (reorderMode) {
                if (feedObj instanceof Collection<?>) {
                    state.accumulatedElements.addAll((Collection<?>) feedObj);
                }
                int matchCount = countMatchingMediaElements(state.accumulatedElements, selected);
                if (matchCount < MIN_REORDER_MATCHES
                        && hasNextCursor
                        && state.attempts < MAX_REORDER_PAGE_FETCHES) {
                    state.attempts++;
                    return true;
                }

                EMPTY_PAGE_STATES.remove(continuation);
                if (state.attempts > 0 && state.firstPageResult != null) {
                    List<Object> reordered = reorderElements(state.accumulatedElements, selected);
                    setFieldValue(state.firstPageResult, feedField, reordered);
                    setFieldValue(state.firstPageResult, cursorField, nextCursor);
                    setFieldValue(outcome, valueField, state.firstPageResult);
                }
                return false;
            }

            if (isEmpty && hasNextCursor && state.attempts < MAX_EMPTY_PAGE_FETCHES) {
                state.attempts++;
                return true;
            }

            EMPTY_PAGE_STATES.remove(continuation);
            String finalCursor = isEmpty ? null : nextCursor;
            if (state.firstPageResult != null && state.firstPageResult != pageResult) {
                setFieldValue(state.firstPageResult, feedField, feedObj);
                setFieldValue(state.firstPageResult, cursorField, finalCursor);
                setFieldValue(outcome, valueField, state.firstPageResult);
            } else if (isEmpty && hasNextCursor) {
                setFieldValue(pageResult, cursorField, null);
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "shouldFetchNextPageForEmptyFilter failure", ex);
            EMPTY_PAGE_STATES.remove(continuation);
        }
        return false;
    }

    /**
     * Hooked inside CombinedSearchResults event collector when a dropdown option is clicked.
     * Returns true if the event belongs to our synthetic Media Type modifier.
     */
    public static boolean handleModifierEvent(Object viewModel, Object event) {
        if (viewModel == null || event == null) {
            return false;
        }
        try {
            String modifierId = (String) getFieldValue(event, getModifierEventIdFieldName());
            if (!MODIFIER_ID.equals(modifierId)) {
                return false;
            }

            String behaviorId = (String) getFieldValue(event, getModifierEventBehaviorIdFieldName());
            MediaType newSelection = MediaType.fromBehaviorId(behaviorId);

            Object controller = getFieldValue(viewModel, getViewModelControllerFieldName());
            if (controller != null) {
                CONTROLLER_SELECTION.put(controller, newSelection);

                // Sync FilterValues.postTypes immediately before reload.
                Object filterValues = invokeMethod0(controller, getControllerGetValuesMethodName());
                if (filterValues != null) {
                    recordQuerySelection(filterValues, newSelection);
                    applyFilterValuesForMedia(controller, filterValues);
                }

                // Refresh localModifiers in StateFlow immediately so chip text & checkmark update.
                Object flow = invokeMethod0(controller, getControllerGetMetadataFlowMethodName());
                Object currentMetadata = invokeMethod0Safe(flow, "getValue");
                if (currentMetadata != null) {
                    Object updatedMetadata = onEmitResponseMetadata(controller, currentMetadata);
                    if (updatedMetadata != null) {
                        invokeMethod1(
                                controller,
                                getControllerSetMetadataMethodName(),
                                updatedMetadata
                        );
                    }
                }
            }

            // Trigger paging refresh from page 1.
            invokeMethod0(viewModel, getViewModelReloadMethodName());
            return true;
        } catch (Throwable ex) {
            Logger.printException(() -> "handleModifierEvent failure", ex);
            return false;
        }
    }

    /**
     * Hooked inside SingleContentSearchPagingDataSource after building SearchDynamicMediaElement
     * items from SearchGridComponent. Applies Filter or Reorder based on the user's mode.
     */
    public static void processMediaItems(Object dataSource, List<Object> items) {
        if (dataSource == null || items == null || items.isEmpty()) {
            return;
        }
        try {
            Object controller = getFieldValue(dataSource, getDataSourceControllerFieldName());
            if (controller == null) {
                return;
            }
            Object filterValues = invokeMethod0(controller, getControllerGetValuesMethodName());
            if (filterValues == null) {
                return;
            }
            String pane = (String) getFieldValue(filterValues, getFilterValuesPaneFieldName());
            if (!PANE_MEDIA.equals(pane)) {
                return;
            }
            MediaType selected = getSelected(controller);
            if (selected == MediaType.ALL) {
                return;
            }
            String postFieldName = getMediaElementPostFieldName();
            String mediaElementClassName = getMediaElementClassName();
            if (useReorderMode()) {
                List<Object> reordered = reorderElements(items, selected);
                items.clear();
                items.addAll(reordered);
            } else {
                Iterator<Object> it = items.iterator();
                while (it.hasNext()) {
                    Object element = it.next();
                    if (!isMatchingMediaElement(element, mediaElementClassName, postFieldName, selected)) {
                        it.remove();
                    }
                }
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "processMediaItems failure", ex);
        }
    }

    private static int countMatchingMediaElements(Collection<?> elements, MediaType selected) {
        if (elements == null || elements.isEmpty()) {
            return 0;
        }
        String mediaElementClassName = getMediaElementClassName();
        String postFieldName = getMediaElementPostFieldName();
        int count = 0;
        for (Object element : elements) {
            if (isMatchingMediaElement(element, mediaElementClassName, postFieldName, selected)) {
                count++;
            }
        }
        return count;
    }

    private static List<Object> reorderElements(Collection<?> elements, MediaType selected) {
        List<Object> matching = new ArrayList<>(elements.size());
        List<Object> others = new ArrayList<>(elements.size());
        String mediaElementClassName = getMediaElementClassName();
        String postFieldName = getMediaElementPostFieldName();
        for (Object element : elements) {
            if (element == null) {
                continue;
            }
            if (isMatchingMediaElement(element, mediaElementClassName, postFieldName, selected)) {
                matching.add(element);
            } else {
                others.add(element);
            }
        }
        matching.addAll(others);
        return matching;
    }

    private static boolean isMatchingMediaElement(
            Object element,
            String mediaElementClassName,
            String postFieldName,
            MediaType selected
    ) {
        if (element == null) {
            return false;
        }
        if (mediaElementClassName != null && !mediaElementClassName.isEmpty()
                && !mediaElementClassName.equals(element.getClass().getName())) {
            return false;
        }
        try {
            Object post = getFieldValue(element, postFieldName);
            return classifyPost(post) == selected;
        } catch (Throwable ex) {
            Logger.printException(() -> "isMatchingMediaElement failure", ex);
            return false;
        }
    }

    /**
     * Hooked inside SearchMediaDataSource when preparing full-screen horizontal swipe media lists.
     * In Filter mode on the Media tab, strips filtered-out SearchPosts so swiping left/right only
     * navigates through items matching the selected MediaType. Always returns a fresh ArrayList.
     */
    public static ArrayList<Object> filterFullBleedSearchPosts(
            Object cachedRequest,
            List<Object> posts
    ) {
        if (posts == null || posts.isEmpty()) {
            return new ArrayList<>();
        }
        ArrayList<Object> originalCopy = new ArrayList<>(posts);
        if (cachedRequest == null || useReorderMode()) {
            return originalCopy;
        }
        try {
            Object filterValues = getFieldValue(
                    cachedRequest,
                    getCachedRequestFilterValuesFieldName()
            );
            if (filterValues == null) {
                return originalCopy;
            }
            String pane = (String) getFieldValue(filterValues, getFilterValuesPaneFieldName());
            if (!PANE_MEDIA.equals(pane)) {
                return originalCopy;
            }
            MediaType selected = getSelectionForFilterValues(filterValues);
            if (selected == MediaType.ALL) {
                return originalCopy;
            }
            ArrayList<Object> filtered = new ArrayList<>(originalCopy.size());
            for (Object searchPost : originalCopy) {
                if (searchPost == null) {
                    continue;
                }
                Object link = invokeMethod0Safe(searchPost, "getLink");
                if (link == null || classifyLink(link) == selected) {
                    filtered.add(searchPost);
                }
            }
            return filtered;
        } catch (Throwable ex) {
            Logger.printException(() -> "filterFullBleedSearchPosts failure", ex);
            return originalCopy;
        }
    }

    /**
     * Hooked inside FullBleedDataSource.loadMoreInternal after Search exhaustion.
     * Prevents switching from SearchMediaDataSource to RecommendedMediaDataSource when a Search
     * Media Type filter is active in Filter mode so unfiltered recommended videos are not appended.
     */
    public static boolean shouldKeepSearchDataSource(
            Object dataSource,
            Object fullBleedConfig
    ) {
        if (dataSource == null || fullBleedConfig == null || useReorderMode()) {
            return false;
        }
        try {
            Object params = getFieldValue(fullBleedConfig, getFullBleedConfigParamsFieldName());
            if (params == null) {
                return false;
            }
            String searchKey = asString(getFieldValue(params, getFullBleedParamsKeyFieldName()));
            if (searchKey == null || searchKey.isEmpty()) {
                return false;
            }
            Object cacheHolder = getFieldValue(dataSource, getSmCacheHolderFieldName());
            if (cacheHolder == null) {
                return false;
            }
            Object cacheMapObj = getFieldValue(cacheHolder, getSmCacheMapFieldName());
            if (!(cacheMapObj instanceof Map<?, ?>)) {
                return false;
            }
            Object cachedRequest = ((Map<?, ?>) cacheMapObj).get(searchKey);
            if (cachedRequest == null) {
                return false;
            }
            Object filterValues = getFieldValue(
                    cachedRequest,
                    getCachedRequestFilterValuesFieldName()
            );
            if (filterValues == null) {
                return false;
            }
            String pane = (String) getFieldValue(filterValues, getFilterValuesPaneFieldName());
            if (!PANE_MEDIA.equals(pane)) {
                return false;
            }
            return getSelectionForFilterValues(filterValues) != MediaType.ALL;
        } catch (Throwable ex) {
            Logger.printException(() -> "shouldKeepSearchDataSource failure", ex);
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Media Classification (SearchPostInfo / Link)
    // -------------------------------------------------------------------------

    static MediaType classifyPost(Object post) {
        if (post == null) {
            return MediaType.ALL;
        }
        try {
            return classifyMediaFields(
                    invokeMethod0Safe(post, getPostGalleryGetterName()),
                    asString(invokeMethod0Safe(post, getPostUrlGetterName())),
                    Boolean.TRUE.equals(invokeMethod0Safe(post, getPostIsVideoGetterName())),
                    asString(invokeMethod0Safe(post, getPostHintGetterName())),
                    invokeMethod0Safe(post, getPostPreviewGetterName()),
                    invokeMethod0Safe(post, getPostLinkMediaGetterName())
            );
        } catch (Throwable ex) {
            Logger.printException(() -> "classifyPost failure", ex);
        }
        return MediaType.ALL;
    }

    static MediaType classifyLink(Object link) {
        if (link == null) {
            return MediaType.ALL;
        }
        try {
            return classifyMediaFields(
                    invokeMethod0Safe(link, "getGallery"),
                    asString(invokeMethod0Safe(link, "getUrl")),
                    Boolean.TRUE.equals(invokeMethod0Safe(link, "isVideo")),
                    asString(invokeMethod0Safe(link, "getPostHint")),
                    invokeMethod0Safe(link, "getPreview"),
                    invokeMethod0Safe(link, "getMedia")
            );
        } catch (Throwable ex) {
            Logger.printException(() -> "classifyLink failure", ex);
        }
        return MediaType.ALL;
    }

    private static MediaType classifyMediaFields(
            Object gallery,
            String url,
            boolean isVideo,
            String postHint,
            Object preview,
            Object linkMedia
    ) {
        // 1. Albums / Galleries
        if (gallery != null) {
            Object galleryItems = invokeMethod0Safe(gallery, "getItems");
            if (galleryItems instanceof Collection<?> && !((Collection<?>) galleryItems).isEmpty()) {
                return MediaType.ALBUM;
            }
        }
        if (url != null && url.contains("/gallery/")) {
            return MediaType.ALBUM;
        }

        Object redditVideo = linkMedia != null ? invokeMethod0Safe(linkMedia, "getRedditVideo") : null;
        Object redditVideoPreview = preview != null ? invokeMethod0Safe(preview, "getRedditVideoPreview") : null;

        // 2. GIFs (check before Video so Reddit isGif=true & .gif/.gifv classify as GIF)
        if (Boolean.TRUE.equals(invokeMethod0Safe(redditVideo, "isGif"))
                || Boolean.TRUE.equals(invokeMethod0Safe(redditVideoPreview, "isGif"))) {
            return MediaType.GIF;
        }
        if (hasPathExtension(url, ".gif", ".gifv")) {
            return MediaType.GIF;
        }
        if (previewHasVariant(preview, "getGif")) {
            return MediaType.GIF;
        }

        // 3. Videos
        if (isVideo || redditVideo != null || redditVideoPreview != null) {
            return MediaType.VIDEO;
        }
        if ("hosted:video".equalsIgnoreCase(postHint) || "rich:video".equalsIgnoreCase(postHint)) {
            return MediaType.VIDEO;
        }
        if (hasPathExtension(url, ".mp4", ".webm")) {
            return MediaType.VIDEO;
        }
        if (previewHasVariant(preview, "getMp4")) {
            return MediaType.VIDEO;
        }

        // 4. Static Images
        if ("image".equalsIgnoreCase(postHint)
                || hasPathExtension(url, ".jpg", ".jpeg", ".png", ".webp")
                || preview != null) {
            return MediaType.IMAGE;
        }
        return MediaType.ALL;
    }

    private static void recordQuerySelection(Object filterValues, MediaType selected) {
        String key = extractQuerySelectionKey(filterValues);
        if (key != null && !key.isEmpty()) {
            QUERY_SELECTION.put(key, selected);
        }
    }

    private static MediaType getSelectionForFilterValues(Object filterValues) {
        String key = extractQuerySelectionKey(filterValues);
        if (key != null) {
            MediaType type = QUERY_SELECTION.get(key);
            if (type != null) {
                return type;
            }
        }
        return MediaType.ALL;
    }

    private static String extractQuerySelectionKey(Object filterValues) {
        if (filterValues == null) {
            return null;
        }
        try {
            Object queryObj = getFieldValue(filterValues, getFilterValuesQueryFieldName());
            String queryText = asString(invokeMethod0Safe(queryObj, "getQuery"));
            return queryText != null ? queryText.toLowerCase(Locale.ROOT) : null;
        } catch (Throwable ex) {
            Logger.printException(() -> "extractQuerySelectionKey failure", ex);
            return null;
        }
    }

    private static boolean previewHasVariant(Object preview, String variantGetter) {
        if (preview == null) {
            return false;
        }
        Object images = invokeMethod0Safe(preview, "getImages");
        if (!(images instanceof List<?>)) {
            return false;
        }
        List<?> imageList = (List<?>) images;
        if (imageList.isEmpty()) {
            return false;
        }
        Object firstImage = imageList.get(0);
        Object variants = invokeMethod0Safe(firstImage, "getVariants");
        return variants != null && invokeMethod0Safe(variants, variantGetter) != null;
    }

    private static boolean hasPathExtension(String url, String... extensions) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        int queryIdx = lower.indexOf('?');
        if (queryIdx >= 0) {
            lower = lower.substring(0, queryIdx);
        }
        int hashIdx = lower.indexOf('#');
        if (hashIdx >= 0) {
            lower = lower.substring(0, hashIdx);
        }
        for (String ext : extensions) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private static String asString(Object obj) {
        return obj instanceof String ? (String) obj : null;
    }

    // -------------------------------------------------------------------------
    // Synthetic UI Model Construction
    // -------------------------------------------------------------------------

    private static Object createSyntheticDropdown(MediaType selected, Object sampleTelemetry) {
        try {
            Class<?> dropdownCls = resolveClass(getSearchDropdownClassName());
            Class<?> presentationCls = resolveClass(getDropdownPresentationClassName());
            Class<?> optionCls = resolveClass(getDropdownOptionClassName());
            Class<?> behaviorCls = resolveClass(getFilterBehaviorClassName());

            Constructor<?> optionCtor = findConstructor(optionCls, 3);
            Constructor<?> behaviorCtor = findConstructor(behaviorCls, 9);
            Constructor<?> presentationCtor = findConstructor(presentationCls, 5);
            Constructor<?> dropdownCtor = findConstructor(dropdownCls, 3);

            Object navType = resolveNavigationType();
            Object telemetry = sampleTelemetry != null ? sampleTelemetry : createFallbackTelemetry();

            List<Object> options = new ArrayList<>();
            List<Object> behaviors = new ArrayList<>();
            for (MediaType type : MediaType.values()) {
                boolean isOptionSelected = (type == selected);
                Object option = optionCtor.newInstance(
                        type.optionTitle,
                        type.optionSubtitle,
                        isOptionSelected
                );
                Object behavior = behaviorCtor.newInstance(
                        type.id,
                        PANE_MEDIA,
                        new ArrayList<>(),
                        false,
                        new ArrayList<>(),
                        navType,
                        "",
                        telemetry,
                        false
                );
                options.add(option);
                behaviors.add(behavior);
            }

            boolean hasActiveFilter = (selected != MediaType.ALL);
            Object presentation = presentationCtor.newInstance(
                    MODIFIER_ID,
                    "Media type",
                    options,
                    selected.chipLabel,
                    hasActiveFilter
            );

            return dropdownCtor.newInstance(MODIFIER_ID, presentation, behaviors);
        } catch (Throwable ex) {
            Logger.printException(() -> "createSyntheticDropdown failure", ex);
            return null;
        }
    }

    private static Object extractTelemetry(Object dropdownModifier) {
        try {
            Object behaviorsObj = invokeMethod0Safe(dropdownModifier, getModifierBehaviorsGetterName());
            if (!(behaviorsObj instanceof List<?>)) {
                return null;
            }
            List<?> behaviors = (List<?>) behaviorsObj;
            if (behaviors.isEmpty()) {
                return null;
            }
            Object firstBehavior = behaviors.get(0);
            if (firstBehavior == null) {
                return null;
            }
            String telemetryField = getBehaviorTelemetryFieldName();
            if (telemetryField != null && !telemetryField.isEmpty()) {
                return getFieldValue(firstBehavior, telemetryField);
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "extractTelemetry failure", ex);
        }
        return null;
    }

    private static Object createFallbackTelemetry() {
        try {
            Class<?> trackingCtxCls = resolveClass(getTrackingContextClassName());
            Constructor<?> trackingCtxCtor = findConstructor(trackingCtxCls, 2);
            Object trackingCtx = trackingCtxCtor.newInstance(null, null);

            Class<?> telemetryCls = resolveClass(getTelemetryClassName());
            Constructor<?> telemetryCtor = findConstructor(telemetryCls, 1);
            return telemetryCtor.newInstance(trackingCtx);
        } catch (Throwable ex) {
            Logger.printException(() -> "createFallbackTelemetry failure", ex);
            return null;
        }
    }

    private static Object resolveNavigationType() throws Exception {
        Class<?> navCls = resolveClass(getSearchNavigationTypeClassName());
        Object[] constants = navCls.getEnumConstants();
        if (constants != null) {
            for (Object c : constants) {
                if ("Replace".equals(((Enum<?>) c).name())) {
                    return c;
                }
            }
            if (constants.length > 0) {
                return constants[0];
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Object resolveFilterPostType(String name) {
        if (name == null) {
            return null;
        }
        try {
            Class<?> cls = resolveClass("com.reddit.search.domain.model.FilterPostType");
            return Enum.valueOf((Class<Enum>) cls, name);
        } catch (Throwable ex) {
            Logger.printException(() -> "resolveFilterPostType failure: " + name, ex);
            return null;
        }
    }

    private static Object toImmutableList(Iterable<?> iterable) {
        try {
            Class<?> helperCls = resolveClass(getImmutableListHelperClassName());
            Method method = findMethod1(helperCls, getImmutableListHelperMethodName());
            return method.invoke(null, iterable);
        } catch (Throwable ex) {
            Logger.printException(() -> "toImmutableList failure", ex);
            return null;
        }
    }

    private static Object copyFilterValuesWithPostTypes(Object oldValues, List<?> newPostTypes) {
        try {
            Constructor<?> ctor = findConstructor(oldValues.getClass(), 9);
            String order = getFilterValuesFieldsOrder();
            String[] fieldNames = order.split(",");
            if (fieldNames.length < 9) {
                return null;
            }
            String postTypesField = getFilterValuesPostTypesFieldName();
            Object[] args = new Object[9];
            for (int i = 0; i < 9; i++) {
                String name = fieldNames[i].trim();
                args[i] = name.equals(postTypesField)
                        ? newPostTypes
                        : getFieldValue(oldValues, name);
            }
            return ctor.newInstance(args);
        } catch (Throwable ex) {
            Logger.printException(() -> "copyFilterValuesWithPostTypes failure", ex);
            return null;
        }
    }

    private static Object copyResponseMetadataWithLocalModifiers(
            Object oldMetadata,
            Object newLocalModifiers
    ) {
        try {
            Constructor<?> ctor = findConstructor(oldMetadata.getClass(), 10);
            String order = getResponseMetadataFieldsOrder();
            String[] fieldNames = order.split(",");
            if (fieldNames.length < 10) {
                return null;
            }
            String localModifiersField = getResponseMetadataLocalModifiersFieldName();
            Object[] args = new Object[10];
            for (int i = 0; i < 10; i++) {
                String name = fieldNames[i].trim();
                args[i] = name.equals(localModifiersField)
                        ? newLocalModifiers
                        : getFieldValue(oldMetadata, name);
            }
            return ctor.newInstance(args);
        } catch (Throwable ex) {
            Logger.printException(() -> "copyResponseMetadataWithLocalModifiers failure", ex);
            return null;
        }
    }

    private static MediaType getSelected(Object controller) {
        MediaType type = CONTROLLER_SELECTION.get(controller);
        return type != null ? type : MediaType.ALL;
    }

    // -------------------------------------------------------------------------
    // Reflection Utilities (cached)
    // -------------------------------------------------------------------------

    private static Class<?> resolveClass(String name) throws ClassNotFoundException {
        String dotName = name;
        if (dotName.startsWith("L") && dotName.endsWith(";")) {
            dotName = dotName.substring(1, dotName.length() - 1).replace('/', '.');
        } else if (dotName.contains("/")) {
            dotName = dotName.replace('/', '.');
        }
        Class<?> cached = CLASS_CACHE.get(dotName);
        if (cached != null) {
            return cached;
        }
        Class<?> loaded = Class.forName(dotName);
        CLASS_CACHE.put(dotName, loaded);
        return loaded;
    }

    private static Field resolveField(Class<?> cls, String fieldName) throws NoSuchFieldException {
        String key = cls.getName() + "#" + fieldName;
        Field cached = FIELD_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        Class<?> cur = cls;
        while (cur != null) {
            try {
                Field f = cur.getDeclaredField(fieldName);
                f.setAccessible(true);
                FIELD_CACHE.put(key, f);
                return f;
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        throw new NoSuchFieldException(key);
    }

    private static Field[] getInstanceFieldsInOrder(Class<?> cls) {
        List<Field> instanceFields = new ArrayList<>();
        for (Field f : cls.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                f.setAccessible(true);
                instanceFields.add(f);
            }
        }
        return instanceFields.toArray(new Field[0]);
    }

    private static Object getFieldValue(Object target, String fieldName) throws Exception {
        if (target == null || fieldName == null || fieldName.isEmpty()) {
            return null;
        }
        return resolveField(target.getClass(), fieldName).get(target);
    }

    private static void setFieldValue(Object target, String fieldName, Object value) throws Exception {
        if (target == null || fieldName == null || fieldName.isEmpty()) {
            return;
        }
        resolveField(target.getClass(), fieldName).set(target, value);
    }

    private static Object invokeMethod0(Object target, String methodName) throws Exception {
        String key = target.getClass().getName() + "#" + methodName + "()";
        Method m = METHOD_CACHE.get(key);
        if (m == null) {
            m = findMethodInHierarchy(target.getClass(), methodName, 0);
            m.setAccessible(true);
            METHOD_CACHE.put(key, m);
        }
        return m.invoke(target);
    }

    private static Object invokeMethod0Safe(Object target, String methodName) {
        if (target == null || methodName == null || methodName.isEmpty()) {
            return null;
        }
        try {
            return invokeMethod0(target, methodName);
        } catch (Throwable ex) {
            Logger.printException(() -> "invokeMethod0Safe failure: " + methodName, ex);
            return null;
        }
    }

    private static Object invokeMethod1(Object target, String methodName, Object arg) throws Exception {
        String key = target.getClass().getName() + "#" + methodName + "(1)";
        Method m = METHOD_CACHE.get(key);
        if (m == null) {
            m = findMethodInHierarchy(target.getClass(), methodName, 1);
            m.setAccessible(true);
            METHOD_CACHE.put(key, m);
        }
        return m.invoke(target, arg);
    }

    private static Method findMethod1(Class<?> cls, String methodName) throws NoSuchMethodException {
        String key = cls.getName() + "#" + methodName + "(1)";
        Method m = METHOD_CACHE.get(key);
        if (m == null) {
            m = findMethodInHierarchy(cls, methodName, 1);
            m.setAccessible(true);
            METHOD_CACHE.put(key, m);
        }
        return m;
    }

    private static Method findMethodInHierarchy(Class<?> cls, String name, int paramCount)
            throws NoSuchMethodException {
        Class<?> cur = cls;
        while (cur != null) {
            for (Method m : cur.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterTypes().length == paramCount) {
                    return m;
                }
            }
            cur = cur.getSuperclass();
        }
        for (Method m : cls.getMethods()) {
            if (m.getName().equals(name) && m.getParameterTypes().length == paramCount) {
                return m;
            }
        }
        throw new NoSuchMethodException(cls.getName() + "." + name + "/" + paramCount);
    }

    private static Constructor<?> findConstructor(Class<?> cls, int paramCount)
            throws NoSuchMethodException {
        for (Constructor<?> ctor : cls.getDeclaredConstructors()) {
            if (ctor.getParameterTypes().length == paramCount) {
                ctor.setAccessible(true);
                return ctor;
            }
        }
        throw new NoSuchMethodException(cls.getName() + ".<init>/" + paramCount);
    }
}
