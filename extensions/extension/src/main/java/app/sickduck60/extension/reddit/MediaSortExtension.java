package app.sickduck60.extension.reddit;

import app.sickduck60.extension.shared.Logger;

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
 * <p>Obfuscated Reddit classes and fields are accessed through patch-time interfaces ({@code *Access})
 * and small patch-time bridge stubs rather than runtime reflection. Built strictly against Android API 26.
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

        static MediaType fromFilterPostTypeName(String filterPostTypeName) {
            if (filterPostTypeName == null) {
                return ALL;
            }
            for (MediaType type : values()) {
                if (filterPostTypeName.equals(type.filterPostTypeName)) {
                    return type;
                }
            }
            return ALL;
        }
    }

    // -------------------------------------------------------------------------
    // Patch-time interfaces implemented on Reddit classes
    // -------------------------------------------------------------------------

    public interface FilterValuesAccess {
        String patch_mediaSort_getPane();

        List<?> patch_mediaSort_getPostTypes();

        Object patch_mediaSort_getQuery();

        Object patch_mediaSort_withPostTypes(List<?> postTypes);
    }

    public interface QueryAccess {
        String patch_mediaSort_getQuery();

        String patch_mediaSort_getSubredditPrefixed();
    }

    public interface ResponseMetadataAccess {
        Object patch_mediaSort_getLocalModifiers();

        Object patch_mediaSort_withLocalModifiers(Object localModifiers);

        Object patch_mediaSort_createFallbackTelemetry();

        Object patch_mediaSort_createDropdownOption(String title, String subtitle, boolean selected);

        Object patch_mediaSort_createDropdownPresentation(
                String id,
                String title,
                List<?> options,
                String chipLabel,
                boolean hasActiveFilter
        );

        Object patch_mediaSort_createFilterBehavior(
                String behaviorId,
                String pane,
                Object navType,
                Object telemetry
        );

        Object patch_mediaSort_createSearchDropdown(String id, Object presentation, List<?> behaviors);
    }

    public interface OnDropdownItemClickedEventAccess {
        String patch_mediaSort_getModifierId();

        String patch_mediaSort_getBehaviorId();
    }

    public interface FilterBehaviorAccess {
        Object patch_mediaSort_getTelemetry();
    }

    public interface ViewModelAccess {
        Object patch_mediaSort_getController();

        void patch_mediaSort_reload();
    }

    public interface PagingDataSourceAccess {
        Object patch_mediaSort_getController();
    }

    public interface OutcomeSuccessAccess {
        Object patch_mediaSort_getValue();

        void patch_mediaSort_setValue(Object value);
    }

    public interface PageResultAccess {
        List<?> patch_mediaSort_getFeedElements();

        void patch_mediaSort_setFeedElements(List<?> elements);

        String patch_mediaSort_getAfterId();

        void patch_mediaSort_setAfterId(String afterId);
    }

    public interface MediaElementAccess {
        Object patch_mediaSort_getPost();
    }

    public interface MediaSourceAccess {
        Object patch_mediaSort_getGallery();

        String patch_mediaSort_getUrl();

        boolean patch_mediaSort_isVideo();

        String patch_mediaSort_getPostHint();

        Object patch_mediaSort_getPreview();

        Object patch_mediaSort_getMedia();
    }

    public interface SearchPostAccess {
        Object patch_mediaSort_getLink();
    }

    public interface PostGalleryAccess {
        List<?> patch_mediaSort_getItems();
    }

    public interface PreviewAccess {
        List<?> patch_mediaSort_getImages();

        Object patch_mediaSort_getRedditVideoPreview();
    }

    public interface PreviewImageAccess {
        Object patch_mediaSort_getVariants();
    }

    public interface VariantsAccess {
        Object patch_mediaSort_getGif();

        Object patch_mediaSort_getMp4();
    }

    public interface LinkMediaAccess {
        Object patch_mediaSort_getRedditVideo();
    }

    public interface RedditVideoAccess {
        boolean patch_mediaSort_isGif();
    }

    public interface CachedMediaRequestAccess {
        Object patch_mediaSort_getFilterValues();
    }

    public interface SearchMediaDataSourceAccess {
        Object patch_mediaSort_getCacheHolder();
    }

    public interface SearchCacheHolderAccess {
        Map<?, ?> patch_mediaSort_getCacheMap();
    }

    public interface FullBleedConfigAccess {
        Object patch_mediaSort_getParams();
    }

    public interface MediaDataSourceParamsAccess {
        String patch_mediaSort_getKey();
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

    private MediaSortExtension() {
    }

    // -------------------------------------------------------------------------
    // Patch-time configuration & bridge hooks (overwritten by Morphe patch instructions)
    // -------------------------------------------------------------------------

    private static boolean useReorderMode() {
        return false;
    }

    private static Object controllerGetValues(Object controller) {
        return null;
    }

    private static void controllerSetValues(Object controller, Object filterValues) {
    }

    private static Object controllerGetMetadataFlow(Object controller) {
        return null;
    }

    private static void controllerSetMetadata(Object controller, Object metadata) {
    }

    private static Object readStateFlowValue(Object flow) {
        return null;
    }

    private static Object toImmutableList(Iterable<?> iterable) {
        return null;
    }

    private static String getModifierId(Object modifier) {
        return null;
    }

    private static List<?> getModifierBehaviors(Object modifier) {
        return null;
    }

    private static Object resolveFilterPostType(String name) {
        return null;
    }

    private static Object resolveReplaceNavigationType() {
        return null;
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
        if (controller == null || !(filterValues instanceof FilterValuesAccess)) {
            return filterValues;
        }
        try {
            FilterValuesAccess fv = (FilterValuesAccess) filterValues;
            String pane = fv.patch_mediaSort_getPane();
            MediaType selected = getSelected(controller);
            if (PANE_MEDIA.equals(pane)) {
                recordQuerySelection(fv, selected);
            }
            List<Object> desiredPostTypes = null;

            if (PANE_MEDIA.equals(pane) && !useReorderMode() && selected != MediaType.ALL) {
                Object filterPostTypeEnum = resolveFilterPostType(selected.filterPostTypeName);
                if (filterPostTypeEnum != null) {
                    desiredPostTypes = Collections.singletonList(filterPostTypeEnum);
                }
            }

            List<?> currentPostTypes = fv.patch_mediaSort_getPostTypes();
            if (desiredPostTypes == null && (currentPostTypes == null || currentPostTypes.isEmpty())) {
                return filterValues;
            }

            Object updated = fv.patch_mediaSort_withPostTypes(desiredPostTypes);
            if (updated != null) {
                controllerSetValues(controller, updated);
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
        if (controller == null || !(responseMetadata instanceof ResponseMetadataAccess)) {
            return responseMetadata;
        }
        try {
            Object filterValues = controllerGetValues(controller);
            if (!(filterValues instanceof FilterValuesAccess)) {
                return responseMetadata;
            }
            FilterValuesAccess fv = (FilterValuesAccess) filterValues;
            if (!PANE_MEDIA.equals(fv.patch_mediaSort_getPane())) {
                return responseMetadata;
            }

            MediaType selected = getSelected(controller);
            recordQuerySelection(fv, selected);
            ResponseMetadataAccess metadata = (ResponseMetadataAccess) responseMetadata;
            Object localModifiersObj = metadata.patch_mediaSort_getLocalModifiers();

            List<Object> existing = new ArrayList<>();
            Object sampleTelemetry = null;
            if (localModifiersObj instanceof Iterable<?>) {
                for (Object item : (Iterable<?>) localModifiersObj) {
                    if (item == null || MODIFIER_ID.equals(getModifierId(item))) {
                        continue;
                    }
                    if (sampleTelemetry == null) {
                        sampleTelemetry = extractTelemetry(item);
                    }
                    existing.add(item);
                }
            }

            Object syntheticDropdown = createSyntheticDropdown(metadata, selected, sampleTelemetry);
            if (syntheticDropdown == null) {
                return responseMetadata;
            }
            existing.add(syntheticDropdown);

            Object immutableLocalModifiers = toImmutableList(existing);
            if (immutableLocalModifiers == null) {
                return responseMetadata;
            }

            Object cloned = metadata.patch_mediaSort_withLocalModifiers(immutableLocalModifiers);
            return cloned != null ? cloned : responseMetadata;
        } catch (Throwable ex) {
            Logger.printException(() -> "onEmitResponseMetadata failure", ex);
            return responseMetadata;
        }
    }

    /**
     * Multi-page empty-filter scanning runs inside getPagedData before this check, so any still-empty
     * result should show Response.Empty cleanly rather than stalling Paging on an infinite spinner.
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
     *   matching items, accumulates up to MAX_REORDER_PAGE_FETCHES pages and floats matches ahead
     *   of non-matching ones.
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
            Object filterValues = controllerGetValues(controller);
            MediaType selected = getSelected(controller);
            if (!(filterValues instanceof FilterValuesAccess)
                    || !PANE_MEDIA.equals(((FilterValuesAccess) filterValues).patch_mediaSort_getPane())
                    || selected == MediaType.ALL
                    || !(outcome instanceof OutcomeSuccessAccess)) {
                EMPTY_PAGE_STATES.remove(continuation);
                return false;
            }

            OutcomeSuccessAccess success = (OutcomeSuccessAccess) outcome;
            Object pageResultObj = success.patch_mediaSort_getValue();
            if (!(pageResultObj instanceof PageResultAccess)) {
                EMPTY_PAGE_STATES.remove(continuation);
                return false;
            }

            PageResultAccess pageResult = (PageResultAccess) pageResultObj;
            List<?> feedElements = pageResult.patch_mediaSort_getFeedElements();
            boolean isEmpty = feedElements == null || feedElements.isEmpty();
            String nextCursor = pageResult.patch_mediaSort_getAfterId();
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
                if (feedElements != null) {
                    state.accumulatedElements.addAll(feedElements);
                }
                int matchCount = countMatchingMediaElements(state.accumulatedElements, selected);
                if (matchCount < MIN_REORDER_MATCHES
                        && hasNextCursor
                        && state.attempts < MAX_REORDER_PAGE_FETCHES) {
                    state.attempts++;
                    return true;
                }

                EMPTY_PAGE_STATES.remove(continuation);
                if (state.attempts > 0 && state.firstPageResult instanceof PageResultAccess) {
                    PageResultAccess firstPage = (PageResultAccess) state.firstPageResult;
                    firstPage.patch_mediaSort_setFeedElements(reorderElements(state.accumulatedElements, selected));
                    firstPage.patch_mediaSort_setAfterId(nextCursor);
                    success.patch_mediaSort_setValue(firstPage);
                }
                return false;
            }

            if (isEmpty && hasNextCursor && state.attempts < MAX_EMPTY_PAGE_FETCHES) {
                state.attempts++;
                return true;
            }

            EMPTY_PAGE_STATES.remove(continuation);
            String finalCursor = isEmpty ? null : nextCursor;
            if (state.firstPageResult instanceof PageResultAccess && state.firstPageResult != pageResult) {
                PageResultAccess firstPage = (PageResultAccess) state.firstPageResult;
                firstPage.patch_mediaSort_setFeedElements(feedElements);
                firstPage.patch_mediaSort_setAfterId(finalCursor);
                success.patch_mediaSort_setValue(firstPage);
            } else if (isEmpty && hasNextCursor) {
                pageResult.patch_mediaSort_setAfterId(null);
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
        if (!(viewModel instanceof ViewModelAccess)
                || !(event instanceof OnDropdownItemClickedEventAccess)) {
            return false;
        }
        try {
            OnDropdownItemClickedEventAccess clickEvent = (OnDropdownItemClickedEventAccess) event;
            if (!MODIFIER_ID.equals(clickEvent.patch_mediaSort_getModifierId())) {
                return false;
            }

            MediaType newSelection = MediaType.fromBehaviorId(clickEvent.patch_mediaSort_getBehaviorId());
            ViewModelAccess vm = (ViewModelAccess) viewModel;
            Object controller = vm.patch_mediaSort_getController();
            if (controller != null) {
                CONTROLLER_SELECTION.put(controller, newSelection);

                Object filterValues = controllerGetValues(controller);
                if (filterValues instanceof FilterValuesAccess) {
                    recordQuerySelection((FilterValuesAccess) filterValues, newSelection);
                    applyFilterValuesForMedia(controller, filterValues);
                }

                Object flow = controllerGetMetadataFlow(controller);
                Object currentMetadata = flow != null ? readStateFlowValue(flow) : null;
                if (currentMetadata != null) {
                    Object updatedMetadata = onEmitResponseMetadata(controller, currentMetadata);
                    if (updatedMetadata != null) {
                        controllerSetMetadata(controller, updatedMetadata);
                    }
                }
            }

            vm.patch_mediaSort_reload();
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
        if (!(dataSource instanceof PagingDataSourceAccess) || items == null || items.isEmpty()) {
            return;
        }
        try {
            Object controller = ((PagingDataSourceAccess) dataSource).patch_mediaSort_getController();
            if (controller == null) {
                return;
            }
            Object filterValues = controllerGetValues(controller);
            if (!(filterValues instanceof FilterValuesAccess)
                    || !PANE_MEDIA.equals(((FilterValuesAccess) filterValues).patch_mediaSort_getPane())) {
                return;
            }
            MediaType selected = getSelected(controller);
            if (selected == MediaType.ALL) {
                return;
            }
            if (useReorderMode()) {
                List<Object> reordered = reorderElements(items, selected);
                items.clear();
                items.addAll(reordered);
            } else {
                Iterator<Object> it = items.iterator();
                while (it.hasNext()) {
                    if (!isMatchingMediaElement(it.next(), selected)) {
                        it.remove();
                    }
                }
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "processMediaItems failure", ex);
        }
    }

    private static int countMatchingMediaElements(Collection<?> elements, MediaType selected) {
        int count = 0;
        for (Object element : elements) {
            if (isMatchingMediaElement(element, selected)) {
                count++;
            }
        }
        return count;
    }

    private static List<Object> reorderElements(Collection<?> elements, MediaType selected) {
        List<Object> matching = new ArrayList<>(elements.size());
        List<Object> others = new ArrayList<>(elements.size());
        for (Object element : elements) {
            if (element == null) {
                continue;
            }
            if (isMatchingMediaElement(element, selected)) {
                matching.add(element);
            } else {
                others.add(element);
            }
        }
        matching.addAll(others);
        return matching;
    }

    private static boolean isMatchingMediaElement(Object element, MediaType selected) {
        if (!(element instanceof MediaElementAccess)) {
            return false;
        }
        try {
            Object post = ((MediaElementAccess) element).patch_mediaSort_getPost();
            return post instanceof MediaSourceAccess
                    && classifyMedia((MediaSourceAccess) post) == selected;
        } catch (Throwable ex) {
            Logger.printException(() -> "isMatchingMediaElement failure", ex);
            return false;
        }
    }

    /**
     * Hooked inside SearchMediaDataSource when preparing full-screen swipe media lists.
     * In Filter mode on the Media tab, strips filtered-out SearchPosts so swiping only navigates
     * through items matching the selected MediaType. Always returns a fresh ArrayList.
     */
    public static ArrayList<Object> filterFullBleedSearchPosts(
            Object cachedRequest,
            List<Object> posts
    ) {
        if (posts == null || posts.isEmpty()) {
            return new ArrayList<>();
        }
        ArrayList<Object> originalCopy = new ArrayList<>(posts);
        if (!(cachedRequest instanceof CachedMediaRequestAccess) || useReorderMode()) {
            return originalCopy;
        }
        try {
            Object filterValues = ((CachedMediaRequestAccess) cachedRequest).patch_mediaSort_getFilterValues();
            if (!(filterValues instanceof FilterValuesAccess)) {
                return originalCopy;
            }
            FilterValuesAccess fv = (FilterValuesAccess) filterValues;
            if (!PANE_MEDIA.equals(fv.patch_mediaSort_getPane())) {
                return originalCopy;
            }
            MediaType selected = getSelectionForFilterValues(fv);
            if (selected == MediaType.ALL) {
                return originalCopy;
            }
            ArrayList<Object> filtered = new ArrayList<>(originalCopy.size());
            for (Object searchPost : originalCopy) {
                if (!(searchPost instanceof SearchPostAccess)) {
                    continue;
                }
                Object link = ((SearchPostAccess) searchPost).patch_mediaSort_getLink();
                if (!(link instanceof MediaSourceAccess)
                        || classifyMedia((MediaSourceAccess) link) == selected) {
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
        if (!(dataSource instanceof SearchMediaDataSourceAccess)
                || !(fullBleedConfig instanceof FullBleedConfigAccess)
                || useReorderMode()) {
            return false;
        }
        try {
            Object params = ((FullBleedConfigAccess) fullBleedConfig).patch_mediaSort_getParams();
            if (!(params instanceof MediaDataSourceParamsAccess)) {
                return false;
            }
            String searchKey = ((MediaDataSourceParamsAccess) params).patch_mediaSort_getKey();
            if (searchKey == null || searchKey.isEmpty()) {
                return false;
            }
            Object cacheHolder = ((SearchMediaDataSourceAccess) dataSource).patch_mediaSort_getCacheHolder();
            if (!(cacheHolder instanceof SearchCacheHolderAccess)) {
                return false;
            }
            Map<?, ?> cacheMap = ((SearchCacheHolderAccess) cacheHolder).patch_mediaSort_getCacheMap();
            Object cachedRequest = cacheMap != null ? cacheMap.get(searchKey) : null;
            if (!(cachedRequest instanceof CachedMediaRequestAccess)) {
                return false;
            }
            Object filterValues = ((CachedMediaRequestAccess) cachedRequest).patch_mediaSort_getFilterValues();
            if (!(filterValues instanceof FilterValuesAccess)) {
                return false;
            }
            FilterValuesAccess fv = (FilterValuesAccess) filterValues;
            return PANE_MEDIA.equals(fv.patch_mediaSort_getPane())
                    && getSelectionForFilterValues(fv) != MediaType.ALL;
        } catch (Throwable ex) {
            Logger.printException(() -> "shouldKeepSearchDataSource failure", ex);
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Media Classification (SearchPostInfo / Link)
    // -------------------------------------------------------------------------

    private static MediaType classifyMedia(MediaSourceAccess media) {
        if (media == null) {
            return MediaType.ALL;
        }
        try {
            Object gallery = media.patch_mediaSort_getGallery();
            String url = media.patch_mediaSort_getUrl();
            boolean isVideo = media.patch_mediaSort_isVideo();
            String postHint = media.patch_mediaSort_getPostHint();
            Object preview = media.patch_mediaSort_getPreview();
            Object linkMedia = media.patch_mediaSort_getMedia();

            // 1. Albums / Galleries
            if (gallery instanceof PostGalleryAccess) {
                List<?> items = ((PostGalleryAccess) gallery).patch_mediaSort_getItems();
                if (items != null && !items.isEmpty()) {
                    return MediaType.ALBUM;
                }
            }
            if (url != null && url.contains("/gallery/")) {
                return MediaType.ALBUM;
            }

            Object redditVideo = linkMedia instanceof LinkMediaAccess
                    ? ((LinkMediaAccess) linkMedia).patch_mediaSort_getRedditVideo()
                    : null;
            Object redditVideoPreview = preview instanceof PreviewAccess
                    ? ((PreviewAccess) preview).patch_mediaSort_getRedditVideoPreview()
                    : null;

            // 2. GIFs (check before Video so Reddit isGif=true & .gif/.gifv classify as GIF)
            if ((redditVideo instanceof RedditVideoAccess && ((RedditVideoAccess) redditVideo).patch_mediaSort_isGif())
                    || (redditVideoPreview instanceof RedditVideoAccess
                    && ((RedditVideoAccess) redditVideoPreview).patch_mediaSort_isGif())
                    || hasPathExtension(url, ".gif", ".gifv")
                    || previewHasVariant(preview, true)) {
                return MediaType.GIF;
            }

            // 3. Videos
            if (isVideo
                    || redditVideo != null
                    || redditVideoPreview != null
                    || "hosted:video".equalsIgnoreCase(postHint)
                    || "rich:video".equalsIgnoreCase(postHint)
                    || hasPathExtension(url, ".mp4", ".webm")
                    || previewHasVariant(preview, false)) {
                return MediaType.VIDEO;
            }

            // 4. Static Images
            if ("image".equalsIgnoreCase(postHint)
                    || hasPathExtension(url, ".jpg", ".jpeg", ".png", ".webp")
                    || preview != null) {
                return MediaType.IMAGE;
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "classifyMedia failure", ex);
        }
        return MediaType.ALL;
    }

    private static boolean previewHasVariant(Object preview, boolean gif) {
        if (!(preview instanceof PreviewAccess)) {
            return false;
        }
        List<?> images = ((PreviewAccess) preview).patch_mediaSort_getImages();
        if (images == null || images.isEmpty()) {
            return false;
        }
        Object firstImage = images.get(0);
        if (!(firstImage instanceof PreviewImageAccess)) {
            return false;
        }
        Object variants = ((PreviewImageAccess) firstImage).patch_mediaSort_getVariants();
        if (!(variants instanceof VariantsAccess)) {
            return false;
        }
        VariantsAccess v = (VariantsAccess) variants;
        return (gif ? v.patch_mediaSort_getGif() : v.patch_mediaSort_getMp4()) != null;
    }

    private static void recordQuerySelection(FilterValuesAccess filterValues, MediaType selected) {
        String key = extractQuerySelectionKey(filterValues);
        if (key != null && !key.isEmpty()) {
            QUERY_SELECTION.put(key, selected);
        }
    }

    private static MediaType getSelectionForFilterValues(FilterValuesAccess filterValues) {
        if (filterValues == null) {
            return MediaType.ALL;
        }
        try {
            List<?> postTypes = filterValues.patch_mediaSort_getPostTypes();
            if (postTypes != null && postTypes.size() == 1) {
                Object entry = postTypes.get(0);
                if (entry != null) {
                    String name = entry instanceof Enum
                            ? ((Enum<?>) entry).name()
                            : String.valueOf(entry);
                    MediaType direct = MediaType.fromFilterPostTypeName(name);
                    if (direct != MediaType.ALL) {
                        return direct;
                    }
                }
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "getSelectionForFilterValues postTypes lookup failure", ex);
        }
        String key = extractQuerySelectionKey(filterValues);
        if (key != null) {
            MediaType type = QUERY_SELECTION.get(key);
            if (type != null) {
                return type;
            }
        }
        return MediaType.ALL;
    }

    private static String extractQuerySelectionKey(FilterValuesAccess filterValues) {
        if (filterValues == null) {
            return null;
        }
        try {
            Object queryObj = filterValues.patch_mediaSort_getQuery();
            if (!(queryObj instanceof QueryAccess)) {
                return null;
            }
            QueryAccess queryAccess = (QueryAccess) queryObj;
            String queryText = queryAccess.patch_mediaSort_getQuery();
            String subreddit = queryAccess.patch_mediaSort_getSubredditPrefixed();
            String normalizedQuery = queryText != null ? queryText.trim().toLowerCase(Locale.ROOT) : "";
            String normalizedSub = subreddit != null ? subreddit.trim().toLowerCase(Locale.ROOT) : "";
            if (normalizedQuery.isEmpty() && normalizedSub.isEmpty()) {
                return null;
            }
            return normalizedSub + "|" + normalizedQuery;
        } catch (Throwable ex) {
            Logger.printException(() -> "extractQuerySelectionKey failure", ex);
            return null;
        }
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

    // -------------------------------------------------------------------------
    // Synthetic UI Model Construction
    // -------------------------------------------------------------------------

    private static Object createSyntheticDropdown(
            ResponseMetadataAccess factory,
            MediaType selected,
            Object sampleTelemetry
    ) {
        try {
            Object navType = resolveReplaceNavigationType();
            Object telemetry = sampleTelemetry != null
                    ? sampleTelemetry
                    : factory.patch_mediaSort_createFallbackTelemetry();

            List<Object> options = new ArrayList<>();
            List<Object> behaviors = new ArrayList<>();
            for (MediaType type : MediaType.values()) {
                options.add(factory.patch_mediaSort_createDropdownOption(
                        type.optionTitle,
                        type.optionSubtitle,
                        type == selected
                ));
                behaviors.add(factory.patch_mediaSort_createFilterBehavior(
                        type.id,
                        PANE_MEDIA,
                        navType,
                        telemetry
                ));
            }

            Object presentation = factory.patch_mediaSort_createDropdownPresentation(
                    MODIFIER_ID,
                    "Media type",
                    options,
                    selected.chipLabel,
                    selected != MediaType.ALL
            );
            return factory.patch_mediaSort_createSearchDropdown(MODIFIER_ID, presentation, behaviors);
        } catch (Throwable ex) {
            Logger.printException(() -> "createSyntheticDropdown failure", ex);
            return null;
        }
    }

    private static Object extractTelemetry(Object dropdownModifier) {
        try {
            List<?> behaviors = getModifierBehaviors(dropdownModifier);
            if (behaviors == null || behaviors.isEmpty()) {
                return null;
            }
            Object firstBehavior = behaviors.get(0);
            return firstBehavior instanceof FilterBehaviorAccess
                    ? ((FilterBehaviorAccess) firstBehavior).patch_mediaSort_getTelemetry()
                    : null;
        } catch (Throwable ex) {
            Logger.printException(() -> "extractTelemetry failure", ex);
            return null;
        }
    }

    private static MediaType getSelected(Object controller) {
        MediaType type = CONTROLLER_SELECTION.get(controller);
        return type != null ? type : MediaType.ALL;
    }
}
