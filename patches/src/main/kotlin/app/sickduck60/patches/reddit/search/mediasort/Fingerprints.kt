package app.sickduck60.patches.reddit.search.mediasort

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.methodCall
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode

internal object SearchDropdownToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("SearchDropdown(id="),
    ),
)

internal object DropdownPresentationInitFingerprint : Fingerprint(
    name = "<init>",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/util/List;",
        "Ljava/lang/String;",
        "Z",
    ),
    filters = listOf(
        fieldAccess(
            definingClass = "Lcom/reddit/search/domain/model/usermodifiers/PresentationTypeKey;",
            name = "SearchDropdownPresentation_SearchFilterOptionListPresentation",
            opcode = Opcode.SGET_OBJECT,
        ),
    ),
)

internal object SearchFilterBehaviorToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("SearchFilterBehavior(id="),
    ),
)

internal object OnDropdownItemClickedEventToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("OnDropdownItemClickedEvent(modifierTypename="),
    ),
)

internal object ResponseMetadataToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("ResponseMetadata(queryTags="),
    ),
)

internal object SearchPostInfoToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("SearchPostInfo(id="),
    ),
)

internal object MediaClassifierGifCheckFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf(
        "Z",
        "Lcom/reddit/domain/model/Preview;",
        "Ljava/lang/String;",
        "Lcom/reddit/domain/model/LinkMedia;",
    ),
    filters = listOf(
        string("gif"),
        string("gifv"),
    ),
)

internal object FilterValuesRemoteFingerprint : Fingerprint(
    returnType = "Ljava/util/ArrayList;",
    filters = listOf(
        string("post_types"),
        string(","),
    ),
)

internal object SingleContentSearchPagedDataFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf("L", "L"),
    filters = listOf(
        fieldAccess(
            definingClass = "Lcom/reddit/search/combined/ui/Response;",
            name = "Empty",
            opcode = Opcode.SGET_OBJECT,
        ),
        fieldAccess(
            definingClass = "Lcom/reddit/search/combined/ui/Response;",
            name = "Results",
            opcode = Opcode.SGET_OBJECT,
        ),
    ),
)

internal object CombinedSearchResultsEventCollectorFingerprint : Fingerprint(
    name = "emit",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;", "L"),
    filters = listOf(
        methodCall(
            definingClass = "Lcom/reddit/domain/model/search/Query;",
            name = "getSubredditNsfw",
            opcode = Opcode.INVOKE_VIRTUAL,
        ),
        string("nsfw"),
        string("safe_search"),
    ),
)

internal object CombinedSearchResultsViewModelStateFingerprint : Fingerprint(
    definingClass = "Lcom/reddit/search/combined/ui/CombinedSearchResultsViewModel;",
    returnType = "Ljava/lang/Object;",
    filters = listOf(
        string("posts"),
        string("media"),
        string("hide_chat_bubble"),
    ),
)

internal object SearchMediaInitialFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Lcom/reddit/fullbleedplayer/data/MediaDataSource\$Params;", "Ljava/lang/String;"),
    filters = listOf(
        methodCall(
            definingClass = "Lcom/reddit/domain/model/SearchPost;",
            name = "getLink",
            opcode = Opcode.INVOKE_VIRTUAL,
        ),
    ),
)

internal object SearchMediaFetchResultsFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf("L", "Ljava/lang/String;", "I", "L"),
    filters = listOf(
        methodCall(
            definingClass = "Lcom/reddit/domain/model/SearchPost;",
            name = "getLink",
            opcode = Opcode.INVOKE_VIRTUAL,
        ),
        fieldAccess(
            definingClass = "Lcom/reddit/fullbleedplayer/data/ContentSource;",
            name = "NETWORK",
            opcode = Opcode.SGET_OBJECT,
        ),
    ),
)

internal object FullBleedDataSourceLoadMoreFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf(
        "I",
        "Lcom/reddit/fullbleedplayer/analytics/loadlifecycle/LoadTrigger;",
        "L",
        "Lcom/reddit/fullbleedplayer/data/MediaDataSource\$Params;",
        "L",
    ),
    filters = listOf(
        fieldAccess(
            definingClass = "Lcom/reddit/fullbleedplayer/ui/MediaPage\$Error\$SourceType;",
            name = "BATCH",
            opcode = Opcode.SGET_OBJECT,
        ),
        methodCall(
            definingClass = "Lcom/reddit/fullbleedplayer/ui/MediaPage\$Error\$SourceType;",
            name = "getId",
            opcode = Opcode.INVOKE_VIRTUAL,
        ),
        fieldAccess(
            definingClass = "Lcom/reddit/fullbleedplayer/navigation/VideoEntryPoint;",
            name = "SEARCH",
            opcode = Opcode.SGET_OBJECT,
        ),
        methodCall(
            definingClass = "Lkotlin/jvm/internal/Intrinsics;",
            name = "areEqual",
            opcode = Opcode.INVOKE_STATIC,
        ),
    ),
)
