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
            definingClass = "Lcom/reddit/search/dynamicmodifiers/a;",
            opcode = Opcode.INVOKE_VIRTUAL,
        ),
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
