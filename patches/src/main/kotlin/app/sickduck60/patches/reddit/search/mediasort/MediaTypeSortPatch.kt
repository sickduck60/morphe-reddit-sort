package app.sickduck60.patches.reddit.search.mediasort

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefBy
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.addPatchInterface
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.sickduck60.patches.shared.COMPATIBILITY_REDDIT
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

private const val EXTENSION_PREFIX = "Lapp/sickduck60/extension/reddit/MediaSortExtension"
private const val EXTENSION_CLASS = "$EXTENSION_PREFIX;"
private const val FILTER_VALUES_INTERFACE = "$EXTENSION_PREFIX\$FilterValuesAccess;"
private const val QUERY_INTERFACE = "$EXTENSION_PREFIX\$QueryAccess;"
private const val RESPONSE_METADATA_INTERFACE = "$EXTENSION_PREFIX\$ResponseMetadataAccess;"
private const val DROPDOWN_EVENT_INTERFACE = "$EXTENSION_PREFIX\$OnDropdownItemClickedEventAccess;"
private const val FILTER_BEHAVIOR_INTERFACE = "$EXTENSION_PREFIX\$FilterBehaviorAccess;"
private const val VIEW_MODEL_INTERFACE = "$EXTENSION_PREFIX\$ViewModelAccess;"
private const val PAGING_DATA_SOURCE_INTERFACE = "$EXTENSION_PREFIX\$PagingDataSourceAccess;"
private const val OUTCOME_SUCCESS_INTERFACE = "$EXTENSION_PREFIX\$OutcomeSuccessAccess;"
private const val PAGE_RESULT_INTERFACE = "$EXTENSION_PREFIX\$PageResultAccess;"
private const val MEDIA_ELEMENT_INTERFACE = "$EXTENSION_PREFIX\$MediaElementAccess;"
private const val MEDIA_SOURCE_INTERFACE = "$EXTENSION_PREFIX\$MediaSourceAccess;"
private const val SEARCH_POST_INTERFACE = "$EXTENSION_PREFIX\$SearchPostAccess;"
private const val POST_GALLERY_INTERFACE = "$EXTENSION_PREFIX\$PostGalleryAccess;"
private const val PREVIEW_INTERFACE = "$EXTENSION_PREFIX\$PreviewAccess;"
private const val PREVIEW_IMAGE_INTERFACE = "$EXTENSION_PREFIX\$PreviewImageAccess;"
private const val VARIANTS_INTERFACE = "$EXTENSION_PREFIX\$VariantsAccess;"
private const val LINK_MEDIA_INTERFACE = "$EXTENSION_PREFIX\$LinkMediaAccess;"
private const val REDDIT_VIDEO_INTERFACE = "$EXTENSION_PREFIX\$RedditVideoAccess;"
private const val CACHED_REQUEST_INTERFACE = "$EXTENSION_PREFIX\$CachedMediaRequestAccess;"
private const val SEARCH_MEDIA_DS_INTERFACE = "$EXTENSION_PREFIX\$SearchMediaDataSourceAccess;"
private const val SEARCH_CACHE_HOLDER_INTERFACE = "$EXTENSION_PREFIX\$SearchCacheHolderAccess;"
private const val FULL_BLEED_CONFIG_INTERFACE = "$EXTENSION_PREFIX\$FullBleedConfigAccess;"
private const val PARAMS_INTERFACE = "$EXTENSION_PREFIX\$MediaDataSourceParamsAccess;"

@Suppress("unused")
val mediaTypeSortPatch = patch(
    name = "Media type sort",
    description = "Adds a media type filter/sort dropdown (Videos, GIFs, Albums, Images) to Reddit search media results.",
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    extendWith("extensions/extension.mpe")

    val sortMode by stringOption(
        key = "sortMode",
        default = "filter",
        values = mapOf(
            "Filter (only matching media)" to "filter",
            "Reorder (Deprecated - matching media first)" to "reorder",
        ),
        title = "Media sort mode",
        description = "Filter hides non-matching posts and automatically advances past empty pages. Reorder is deprecated (keeps all results and floats matches to the top, which leaves non-matching items below on video-heavy searches).",
    )

    execute {
        val useReorder = sortMode == "reorder"

        // 1. Resolve domain models via stable toString()/constructor fingerprints.
        val searchDropdownClass = SearchDropdownToStringFingerprint.originalClassDef
        val searchDropdownInit = searchDropdownClass.methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 3
        } ?: throw PatchException("Missing 3-arg constructor on SearchDropdown")
        val searchDropdownBaseClassName = searchDropdownClass.superclass
            ?: throw PatchException("Missing superclass on SearchDropdown")

        val searchDropdownBaseClass = classDefBy(searchDropdownBaseClassName)
        val modifierBehaviorsGetter = searchDropdownBaseClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType == "Ljava/util/List;"
        }?.name ?: throw PatchException("Missing behaviors getter on modifier base class")

        val modifierIdGetter = searchDropdownBaseClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType == "Ljava/lang/String;"
        }?.name ?: throw PatchException("Missing id getter on modifier base class")

        val dropdownPresentationClass = DropdownPresentationInitFingerprint.originalClassDef
        val dropdownPresentationInit = DropdownPresentationInitFingerprint.originalMethod
        val dropdownOptionClassName = findDropdownOptionClassName(dropdownPresentationClass.type)
        val dropdownOptionInit = classDefBy(dropdownOptionClassName).methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 3
        } ?: throw PatchException("Missing 3-arg constructor on DropdownOption")

        val behaviorClass = SearchFilterBehaviorToStringFingerprint.originalClassDef
        val behaviorInit = behaviorClass.methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 9
        } ?: throw PatchException("Missing 9-arg constructor on SearchFilterBehavior")
        val searchNavTypeClass = behaviorInit.parameterTypes[5].toString()
        val telemetryClassName = behaviorInit.parameterTypes[7].toString()
        val behaviorTelemetryField = behaviorClass.instanceFields.firstOrNull { f ->
            f.type == telemetryClassName
        } ?: throw PatchException("Missing telemetry field on SearchFilterBehavior")

        val telemetryClass = classDefBy(telemetryClassName)
        val telemetrySingleArgInit = telemetryClass.methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 1
        } ?: throw PatchException("Missing 1-arg constructor on telemetry class")
        val trackingContextClassName = telemetrySingleArgInit.parameterTypes[0].toString()
        val trackingContextTwoArgInit = classDefBy(trackingContextClassName).methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 2
        } ?: throw PatchException("Missing 2-arg constructor on tracking context class")

        // 2. Resolve OnDropdownItemClickedEvent fields in exact IGET_OBJECT order from its toString().
        val eventClass = OnDropdownItemClickedEventToStringFingerprint.originalClassDef
        val eventToString = OnDropdownItemClickedEventToStringFingerprint.originalMethod
        val eventFieldOrder = extractIgetObjectFieldsInOrder(eventToString, eventClass.type)
        if (eventFieldOrder.size < 3) {
            throw PatchException("Missing fields on OnDropdownItemClickedEvent: $eventFieldOrder")
        }
        val modifierEventIdField = eventFieldOrder[1]
        val modifierEventBehaviorIdField = eventFieldOrder[2]

        // 3. Resolve ResponseMetadata class, localModifiers field, and 10-arg constructor field order.
        val metadataClass = ResponseMetadataToStringFingerprint.originalClassDef
        val metadataFields = extractFieldsAfterStrings(
            ResponseMetadataToStringFingerprint.originalMethod,
            listOf(", localModifiers="),
        )
        val metadataLocalModifiersField = metadataFields[", localModifiers="]
            ?: throw PatchException("Missing localModifiers field on ResponseMetadata")
        val metadataFullInit = metadataClass.methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 10
        } ?: throw PatchException("Missing 10-arg constructor on ResponseMetadata")
        val metadataConstructorFields = extractConstructorFields(metadataFullInit, 10)

        // 4. Resolve FilterValues fields and 9-arg constructor field order.
        val filterValuesClass = classDefBy("Lcom/reddit/search/domain/model/FilterValues;")
        val filterValuesFullInit = filterValuesClass.methods.firstOrNull { m ->
            m.name == "<init>" && m.parameters.size == 9
        } ?: throw PatchException("Missing 9-arg constructor on FilterValues")
        val filterValuesConstructorFields = extractConstructorFields(filterValuesFullInit, 9)

        val filterValuesPostTypesField = findFieldBeforeString(
            FilterValuesRemoteFingerprint.originalMethod,
            "Lcom/reddit/search/domain/model/FilterValues;",
            "Ljava/util/List;",
            "post_types",
        ) ?: filterValuesConstructorFields.getOrNull(4)
            ?: throw PatchException("Missing postTypes field on FilterValues")

        val filterValuesQueryField = filterValuesClass.instanceFields.firstOrNull { f ->
            f.type == "Lcom/reddit/domain/model/search/Query;"
        } ?: throw PatchException("Missing query field on FilterValues")

        val vmStateMethod = CombinedSearchResultsViewModelStateFingerprint.method
        val filterValuesPaneField = findFieldOnClassInMethod(
            vmStateMethod,
            "Lcom/reddit/search/domain/model/FilterValues;",
            "Ljava/lang/String;",
        ) ?: filterValuesConstructorFields.getOrNull(6)
            ?: throw PatchException("Missing pane field on FilterValues")

        // 5. Resolve CombinedSearchResultsViewModel controller field and reload method.
        val vmControllerField = findFieldOnClassInMethod(
            vmStateMethod,
            "Lcom/reddit/search/combined/ui/CombinedSearchResultsViewModel;",
            null,
        ) ?: throw PatchException("Missing FilterController field on CombinedSearchResultsViewModel")

        val vmClass = classDefBy("Lcom/reddit/search/combined/ui/CombinedSearchResultsViewModel;")
        val vmControllerClass = classDefBy(vmControllerField.type)

        val controllerGetValuesMethod = vmControllerClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType == "Lcom/reddit/search/domain/model/FilterValues;"
        }?.name ?: throw PatchException("Missing getFilterValues method on FilterController")

        val controllerSetValuesMethod = vmControllerClass.methods.firstOrNull { m ->
            m.parameters.size == 1 &&
                m.parameterTypes[0].toString() == "Lcom/reddit/search/domain/model/FilterValues;" &&
                m.returnType == "V"
        }?.name ?: throw PatchException("Missing setFilterValues method on FilterController")

        val controllerGetMetadataFlowMethodRef = vmControllerClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType.contains("kotlinx/coroutines/flow/")
        } ?: throw PatchException("Missing metadata StateFlow getter on FilterController")

        val controllerSetMetadataMethod = vmControllerClass.methods.firstOrNull { m ->
            m.parameters.size == 1 &&
                m.parameterTypes[0].toString() == metadataClass.type &&
                m.returnType == "V"
        }?.name ?: throw PatchException("Missing setMetadata method on FilterController")

        // 6. Resolve SearchPostInfo media getters via media classifier calls.
        val postInfoClass = SearchPostInfoToStringFingerprint.originalClassDef
        val gifCheckMethod = MediaClassifierGifCheckFingerprint.originalMethod
        val (postIsVideoMethod, postUrlMethod, postHintMethod) = resolvePostMediaGetters(
            postInfoClass = postInfoClass,
            gifCheckMethod = gifCheckMethod,
        )
        val postPreviewMethod = postInfoClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType == "Lcom/reddit/domain/model/Preview;"
        } ?: throw PatchException("Missing Preview getter on SearchPostInfo")
        val postLinkMediaMethod = postInfoClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType == "Lcom/reddit/domain/model/LinkMedia;"
        } ?: throw PatchException("Missing LinkMedia getter on SearchPostInfo")
        val postGalleryMethod = postInfoClass.methods.firstOrNull { m ->
            m.parameters.isEmpty() && m.returnType == "Lcom/reddit/domain/model/PostGallery;"
        } ?: throw PatchException("Missing PostGallery getter on SearchPostInfo")

        // 7. Locate SingleContentSearchPagingDataSource (getPagedData & mapDynamicComponentsElements).
        val pagedDataMethod = SingleContentSearchPagedDataFingerprint.method
        val dataSourceClass = SingleContentSearchPagedDataFingerprint.originalClassDef
        val dataSourceControllerField = dataSourceClass.instanceFields.firstOrNull { f ->
            f.type == vmControllerClass.type
        } ?: throw PatchException("Missing controller field on SingleContentSearchPagingDataSource")

        val pagedDataInsns = pagedDataMethod.instructions.toList()

        val getValuesCallIdx = pagedDataInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == vmControllerClass.type && mr.name == controllerGetValuesMethod
                } == true
        }
        if (getValuesCallIdx < 0) throw PatchException("Missing getValues call in getPagedData")
        val getValuesReg = (pagedDataInsns[getValuesCallIdx] as FiveRegisterInstruction).registerC
        val filterValuesMoveIdx = getValuesCallIdx + 1
        val filterValuesReg = (pagedDataInsns[filterValuesMoveIdx] as OneRegisterInstruction).registerA

        val setMetadataCallIdx = pagedDataInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == vmControllerClass.type && mr.name == controllerSetMetadataMethod
                } == true
        }
        if (setMetadataCallIdx < 0) throw PatchException("Missing setMetadata call in getPagedData")
        val setMetadataInsn = pagedDataInsns[setMetadataCallIdx] as FiveRegisterInstruction
        val emitCtrlReg = setMetadataInsn.registerC
        val emitMetaReg = setMetadataInsn.registerD

        val immutableHelperRef = pagedDataInsns.subList(0, setMetadataCallIdx).lastOrNull { insn ->
            insn.opcode == Opcode.INVOKE_STATIC &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.parameterTypes.size == 1 && mr.parameterTypes[0].toString() == "Ljava/lang/Iterable;"
                } == true
        }?.let { (it as ReferenceInstruction).reference as MethodReference }
            ?: throw PatchException("Missing ImmutableList helper in getPagedData")

        val isEmptyIdx = pagedDataInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == "Ljava/util/List;" && mr.name == "isEmpty"
                } == true
        }
        if (isEmptyIdx < 0) throw PatchException("Missing List.isEmpty check in getPagedData")
        val emptyMoveIdx = isEmptyIdx + 1
        val isEmptyReg = (pagedDataInsns[emptyMoveIdx] as OneRegisterInstruction).registerA
        val searchResultIgetIdx = (isEmptyIdx - 1 downTo 0).firstOrNull { idx ->
            val insn = pagedDataInsns[idx]
            insn.opcode == Opcode.IGET_OBJECT &&
                ((insn as ReferenceInstruction).reference as FieldReference).type == "Ljava/util/List;"
        } ?: throw PatchException("Missing search result list iget-object before isEmpty")
        val searchResultIget = pagedDataInsns[searchResultIgetIdx] as TwoRegisterInstruction
        val searchResultIgetRef = (searchResultIget as ReferenceInstruction).reference as FieldReference
        var searchResultObjReg = searchResultIget.registerB
        if (searchResultObjReg == isEmptyReg) {
            for (k in (searchResultIgetIdx - 1) downTo maxOf(0, searchResultIgetIdx - 4)) {
                val prev = pagedDataInsns[k]
                if ((prev.opcode == Opcode.MOVE_OBJECT || prev.opcode == Opcode.MOVE_OBJECT_FROM16) &&
                    (prev as TwoRegisterInstruction).registerA == searchResultObjReg
                ) {
                    searchResultObjReg = prev.registerB
                    break
                }
            }
        }
        if (searchResultObjReg == isEmptyReg) {
            throw PatchException("Search result object register would be clobbered by isEmpty result")
        }
        val searchResultPair = Pair(searchResultObjReg, searchResultIgetRef.definingClass)
        val searchResultClass = classDefBy(searchResultPair.second)
        val pageResultFeedElementsField = searchResultIgetRef
        val nextCursorField = searchResultClass.instanceFields.firstOrNull { f ->
            f.type == "Ljava/lang/String;"
        } ?: throw PatchException("Missing nextCursor field on search response class")

        // Resolve multi-page empty-filter retry loop site inside getPagedData (Hook B0).
        val thisParamReg = (pagedDataInsns[0] as TwoRegisterInstruction).registerB
        val getPageCallIdx = pagedDataInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_VIRTUAL_RANGE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == dataSourceClass.type && mr.parameterTypes.size == 6
                } == true
        }
        if (getPageCallIdx < 0) throw PatchException("Missing getDynamicComponentsPage call in getPagedData")
        val getPageCallInsn = pagedDataInsns[getPageCallIdx] as RegisterRangeInstruction
        val getPageCallRef = (getPageCallInsn as ReferenceInstruction).reference as MethodReference
        val pageStartReg = getPageCallInsn.startRegister
        val pageContReg = pageStartReg + 6
        if (pageContReg > 15 || emitCtrlReg > 15 || emitCtrlReg <= pageContReg) {
            throw PatchException("Unexpected getPagedData register layout for multi-page filter loop")
        }

        val ifNeIdx = pagedDataInsns.drop(getPageCallIdx).indexOfFirst { insn ->
            insn.opcode == Opcode.IF_NE
        }.let { if (it >= 0) it + getPageCallIdx else -1 }
        if (ifNeIdx < 0) throw PatchException("Missing COROUTINE_SUSPENDED check in getPagedData")
        val ifNeInsn = pagedDataInsns[ifNeIdx] as TwoRegisterInstruction
        val pageOutcomeReg = ifNeInsn.registerA
        val suspendedReg = ifNeInsn.registerB
        if (suspendedReg <= pageContReg || pageOutcomeReg > 15) {
            throw PatchException("Unexpected COROUTINE_SUSPENDED register layout in getPagedData")
        }

        val outcomeCastIdx = pagedDataInsns.drop(ifNeIdx).indexOfFirst { insn ->
            insn.opcode == Opcode.CHECK_CAST
        }.let { if (it >= 0) it + ifNeIdx else -1 }
        if (outcomeCastIdx < 0) throw PatchException("Missing outcome check-cast in getPagedData")
        val outcomeCastType =
            ((pagedDataInsns[outcomeCastIdx] as ReferenceInstruction).reference as TypeReference).type
        val origIsFirstReg = (pagedDataInsns[outcomeCastIdx - 1] as? TwoRegisterInstruction)?.registerA
            ?: throw PatchException("Missing origIsFirst move before outcome check-cast")
        if (origIsFirstReg != pageStartReg) {
            throw PatchException("Unexpected origIsFirst register in getPagedData")
        }

        val i0FieldRef = pagedDataInsns.subList(0, getPageCallIdx).firstOrNull { insn ->
            insn.opcode == Opcode.IGET &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.let { fr ->
                    fr.name.startsWith("I$") && fr.type == "I"
                } == true &&
                (insn as TwoRegisterInstruction).registerA == origIsFirstReg &&
                insn.registerB == pageContReg
        }?.let { (it as ReferenceInstruction).reference as FieldReference }
            ?: throw PatchException("Missing I0 field read on getPagedData continuation")

        val searchContextParamType = getPageCallRef.parameterTypes[1].toString()
        val requestParamsType = getPageCallRef.parameterTypes[2].toString()
        val filterValuesGetterRef = (pagedDataInsns[getValuesCallIdx] as ReferenceInstruction).reference as MethodReference
        val searchContextGetterRef = pagedDataInsns.subList(getValuesCallIdx + 1, getPageCallIdx).firstOrNull { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == vmControllerClass.type && mr.returnType == searchContextParamType && mr.parameterTypes.isEmpty()
                } == true
        }?.let { (it as ReferenceInstruction).reference as MethodReference }
            ?: throw PatchException("Missing search context getter call in getPagedData")
        val requestParamsGetterRef = pagedDataInsns.subList(getValuesCallIdx + 1, getPageCallIdx).firstOrNull { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == vmControllerClass.type && mr.returnType == requestParamsType && mr.parameterTypes.isEmpty()
                } == true
        }?.let { (it as ReferenceInstruction).reference as MethodReference }
            ?: throw PatchException("Missing request params getter call in getPagedData")

        val outcomeSuccessType = pagedDataInsns.drop(outcomeCastIdx + 1).firstOrNull { insn ->
            insn.opcode == Opcode.INSTANCE_OF
        }?.let { ((it as ReferenceInstruction).reference as TypeReference).type }
            ?: throw PatchException("Missing Success instance-of check in getPagedData")
        val outcomeSuccessClass = classDefBy(outcomeSuccessType)
        val outcomeSuccessValueField = outcomeSuccessClass.instanceFields.firstOrNull { f ->
            f.type == "Ljava/lang/Object;"
        } ?: throw PatchException("Missing value field on outcome Success wrapper")

        // Resolve mapDynamicComponentsElements on SingleContentSearchPagingDataSource.
        val mapElementsMethod = mutableClassDefBy(dataSourceClass.type).methods.firstOrNull { method ->
            method.parameters.size == 2 &&
                method.parameterTypes[0].toString() == "Ljava/util/List;" &&
                method.returnType == "Ljava/lang/Object;" &&
                method.instructions.any { insn ->
                    insn.opcode == Opcode.INVOKE_VIRTUAL &&
                        ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                            mr.definingClass == "Lcom/reddit/domain/model/search/Query;" && mr.name == "isScoped"
                        } == true
                }
        } ?: throw PatchException("Missing mapDynamicComponentsElements method")

        val mapInsns = mapElementsMethod.instructions.toList()
        val mediaElementInitIdx = mapInsns.indexOfFirst { insn ->
            (insn.opcode == Opcode.INVOKE_DIRECT || insn.opcode == Opcode.INVOKE_DIRECT_RANGE) &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.name == "<init>" &&
                        mr.parameterTypes.size >= 10 &&
                        mr.parameterTypes[0].toString() == postInfoClass.type
                } == true
        }
        if (mediaElementInitIdx < 0) throw PatchException("Missing SearchDynamicMediaElement.<init> call")
        val mediaElementClassName =
            ((mapInsns[mediaElementInitIdx] as ReferenceInstruction).reference as MethodReference).definingClass
        val mediaElementClass = classDefBy(mediaElementClassName)
        val mediaElementPostField = mediaElementClass.instanceFields.firstOrNull { f ->
            f.type == postInfoClass.type
        } ?: throw PatchException("Missing post field on SearchDynamicMediaElement")

        val addAllIdx = mapInsns.drop(mediaElementInitIdx).indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == "Ljava/util/List;" && mr.name == "addAll"
                } == true
        }.let { if (it >= 0) it + mediaElementInitIdx else -1 }
        if (addAllIdx < 0) throw PatchException("Missing List.addAll after media element loop")
        val addAllInsn = mapInsns[addAllIdx] as FiveRegisterInstruction
        val addAllReceiverReg = addAllInsn.registerC
        val mediaListReg = addAllInsn.registerD
        val dataSourceSelfReg = mapInsns.subList(0, mediaElementInitIdx).lastOrNull { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.definingClass == dataSourceClass.type
        }?.let { (it as TwoRegisterInstruction).registerB }
            ?: throw PatchException("Missing low-register DataSource self before SearchDynamicMediaElement")

        // Optional second hook site for RowComponent horizontal media clusters.
        val rowMediaInitIdx = mapInsns.drop(addAllIdx + 1).indexOfFirst { insn ->
            (insn.opcode == Opcode.INVOKE_DIRECT || insn.opcode == Opcode.INVOKE_DIRECT_RANGE) &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == mediaElementClassName && mr.name == "<init>"
                } == true
        }.let { if (it >= 0) it + addAllIdx + 1 else -1 }

        val rowContainerInitIdx = if (rowMediaInitIdx >= 0) {
            mapInsns.drop(rowMediaInitIdx + 1).indexOfFirst { insn ->
                insn.opcode == Opcode.INVOKE_DIRECT &&
                    ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                        mr.name == "<init>" &&
                            mr.parameterTypes.size == 3 &&
                            mr.parameterTypes[1].toString() == "Ljava/util/ArrayList;"
                    } == true
            }.let { if (it >= 0) it + rowMediaInitIdx + 1 else -1 }
        } else {
            -1
        }

        // 8. Locate OnDropdownItemClickedEvent check & ViewModel reload method inside event collector.
        val collectorMethod = CombinedSearchResultsEventCollectorFingerprint.method
        val collectorInsns = collectorMethod.instructions.toList()
        val eventInstanceOfIdx = collectorInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.INSTANCE_OF &&
                ((insn as? ReferenceInstruction)?.reference as? TypeReference)?.type == eventClass.type
        }
        if (eventInstanceOfIdx < 0) throw PatchException("Missing OnDropdownItemClickedEvent instance-of check in event collector")
        val eventCastInsn = collectorInsns[eventInstanceOfIdx] as TwoRegisterInstruction
        val eventResultReg = eventCastInsn.registerA
        val eventObjReg = eventCastInsn.registerB
        val branchAfterInstanceOfIdx = eventInstanceOfIdx + 2 // right after if-eqz

        val vmReloadMethod = vmClass.methods.firstOrNull { method ->
            method.parameters.isEmpty() && method.returnType == "V" &&
                (method.implementation?.instructions?.count { insn ->
                    insn.opcode == Opcode.INVOKE_INTERFACE
                } ?: 0) == 2
        } ?: throw PatchException("Missing reload() method on CombinedSearchResultsViewModel")

        val collectorViewModelField = classDefBy(collectorMethod.definingClass).instanceFields.firstOrNull { f ->
            f.type == "Lcom/reddit/search/combined/ui/CombinedSearchResultsViewModel;"
        }?.name ?: throw PatchException("Missing ViewModel field on event collector")

        val unitReturnSget = collectorInsns.lastOrNull { insn ->
            insn.opcode == Opcode.SGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.definingClass == "Lkotlin/Unit;"
        }?.let { (it as ReferenceInstruction).reference as FieldReference }
            ?: throw PatchException("Missing Lkotlin/Unit sget-object in event collector")

        // 8b. Locate SearchMediaDataSource initial/fetchResults sites for full-screen media swipe filtering.
        val searchMediaInitialMethod = SearchMediaInitialFingerprint.method
        val smInitInsns = searchMediaInitialMethod.instructions.toList()
        val smCheckCastIdx = smInitInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.CHECK_CAST &&
                ((insn as? ReferenceInstruction)?.reference as? TypeReference)?.type?.let { t ->
                    t != "Lcom/reddit/domain/model/SearchPost;" && t != "Lcom/reddit/domain/model/Link;"
                } == true
        }
        if (smCheckCastIdx < 0) throw PatchException("Missing CachedMediaRequest cast in SearchMediaDataSource.getInitial")
        val cachedRequestType =
            ((smInitInsns[smCheckCastIdx] as ReferenceInstruction).reference as TypeReference).type
        val cachedRequestFilterValuesField = classDefBy(cachedRequestType).instanceFields.firstOrNull { f ->
            f.type == "Lcom/reddit/search/domain/model/FilterValues;"
        } ?: throw PatchException("Missing FilterValues field on CachedMediaRequest")
        val smCacheReg = (smInitInsns[smCheckCastIdx] as OneRegisterInstruction).registerA
        val smListIterIdx = smInitInsns.drop(smCheckCastIdx + 1).indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_INTERFACE &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == "Ljava/util/List;" && mr.name == "iterator"
                } == true
        }.let { if (it >= 0) it + smCheckCastIdx + 1 else -1 }
        if (smListIterIdx < 0) throw PatchException("Missing List.iterator in SearchMediaDataSource.getInitial")
        val smPostsListReg = (smInitInsns[smListIterIdx] as FiveRegisterInstruction).registerC
        val smSaveCacheReg = (0..15).firstOrNull { r ->
            r != smCacheReg && r != smPostsListReg &&
                smInitInsns.subList(0, smListIterIdx).none { insn ->
                    insnReadsOrWritesRegister(insn, r)
                }
        } ?: throw PatchException("No free register to preserve CachedMediaRequest in SearchMediaDataSource.getInitial")

        val searchMediaFetchMethod = SearchMediaFetchResultsFingerprint.method
        val smFetchInsns = searchMediaFetchMethod.instructions.toList()
        val smFetchCacheCastIdx = smFetchInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.CHECK_CAST &&
                ((insn as? ReferenceInstruction)?.reference as? TypeReference)?.type == cachedRequestType
        }
        if (smFetchCacheCastIdx < 0) throw PatchException("Missing CachedMediaRequest cast in SearchMediaDataSource.fetchResults")
        val smFetchCacheReg = (smFetchInsns[smFetchCacheCastIdx] as OneRegisterInstruction).registerA
        val smGetLinkIdx = smFetchInsns.indexOfLast { insn ->
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == "Lcom/reddit/domain/model/SearchPost;" && mr.name == "getLink"
                } == true
        }
        if (smGetLinkIdx < 0) throw PatchException("Missing SearchPost.getLink in SearchMediaDataSource.fetchResults")
        val smPostListIterIdx = smFetchInsns.subList(0, smGetLinkIdx).lastOrNull { insn ->
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == "Ljava/util/ArrayList;" && mr.name == "iterator"
                } == true
        }?.let { smFetchInsns.indexOf(it) }
            ?: throw PatchException("Missing ArrayList.iterator before SearchPost.getLink")
        val smFetchPostsReg = (smFetchInsns[smPostListIterIdx] as FiveRegisterInstruction).registerC
        val smNewListBeforeLinkLoopIdx = smFetchInsns.subList(0, smPostListIterIdx).indexOfLast { insn ->
            insn.opcode == Opcode.NEW_INSTANCE &&
                ((insn as? ReferenceInstruction)?.reference as? TypeReference)?.type == "Ljava/util/ArrayList;"
        }
        if (smNewListBeforeLinkLoopIdx < 0) throw PatchException("Missing ArrayList alloc before link conversion loop")

        // 8c. Locate Search -> Recommended fallback switch inside FullBleedDataSource.loadMoreInternal.
        val smCacheHolderRef = smInitInsns.subList(0, smCheckCastIdx).firstOrNull { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.definingClass ==
                searchMediaInitialMethod.definingClass
        }?.let { (it as ReferenceInstruction).reference as FieldReference }
            ?: throw PatchException("Missing cache holder field in SearchMediaDataSource.getInitial")
        val smCacheMapField = classDefBy(smCacheHolderRef.type).instanceFields.firstOrNull { f ->
            f.type == "Ljava/util/LinkedHashMap;"
        } ?: throw PatchException("Missing LinkedHashMap cache field on ${smCacheHolderRef.type}")

        val fbpLoadMoreMethod = FullBleedDataSourceLoadMoreFingerprint.method
        val fbpInsns = fbpLoadMoreMethod.instructions.toList()
        val fbpSearchPointIdx = fbpInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.SGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.let { fr ->
                    fr.definingClass == "Lcom/reddit/fullbleedplayer/navigation/VideoEntryPoint;" &&
                        fr.name == "SEARCH"
                } == true
        }
        if (fbpSearchPointIdx < 0) throw PatchException("Missing VideoEntryPoint.SEARCH in FullBleedDataSource.loadMoreInternal")
        val fbpEntryPointFieldIdx = fbpInsns.subList(0, fbpSearchPointIdx).indexOfLast { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.type ==
                "Lcom/reddit/fullbleedplayer/navigation/VideoEntryPoint;"
        }
        if (fbpEntryPointFieldIdx < 0) throw PatchException("Missing entryPoint read before VideoEntryPoint.SEARCH")
        val fbpConfigFieldIdx = fbpInsns.subList(0, fbpEntryPointFieldIdx).indexOfLast { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.definingClass ==
                fbpLoadMoreMethod.definingClass
        }
        if (fbpConfigFieldIdx < 0) throw PatchException("Missing config field read before entryPoint read")
        val fbpConfigFieldRef = (fbpInsns[fbpConfigFieldIdx] as ReferenceInstruction).reference as FieldReference
        val fbpThisReg = (fbpInsns[fbpConfigFieldIdx] as TwoRegisterInstruction).registerB
        val fbpActiveSourceIdx = fbpInsns.drop(fbpSearchPointIdx + 1).indexOfFirst { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                ((insn as? ReferenceInstruction)?.reference as? FieldReference)?.definingClass ==
                fbpLoadMoreMethod.definingClass
        }.let { if (it >= 0) it + fbpSearchPointIdx + 1 else -1 }
        if (fbpActiveSourceIdx < 0) throw PatchException("Missing active data source field read after VideoEntryPoint.SEARCH")
        val fbpActiveSourceRef = (fbpInsns[fbpActiveSourceIdx] as ReferenceInstruction).reference as FieldReference
        val fbpAreEqualIdx = fbpInsns.drop(fbpActiveSourceIdx + 1).indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_STATIC &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                    mr.definingClass == "Lkotlin/jvm/internal/Intrinsics;" && mr.name == "areEqual"
                } == true
        }.let { if (it >= 0) it + fbpActiveSourceIdx + 1 else -1 }
        if (fbpAreEqualIdx < 0 || fbpAreEqualIdx + 1 >= fbpInsns.size ||
            fbpInsns[fbpAreEqualIdx + 1].opcode != Opcode.MOVE_RESULT
        ) {
            throw PatchException("Missing Intrinsics.areEqual result in FullBleedDataSource.loadMoreInternal")
        }
        val fbpMoveEqualIdx = fbpAreEqualIdx + 1
        val fbpBoolReg = (fbpInsns[fbpMoveEqualIdx] as OneRegisterInstruction).registerA
        val fbpScratchReg = (fbpInsns[fbpSearchPointIdx] as OneRegisterInstruction).registerA
        if (fbpThisReg >= 16 || fbpBoolReg >= 16 || fbpScratchReg >= 16 ||
            fbpBoolReg == fbpScratchReg || fbpThisReg == fbpBoolReg || fbpThisReg == fbpScratchReg
        ) {
            throw PatchException("Incompatible registers for FullBleedDataSource fallback guard: $fbpThisReg/$fbpBoolReg/$fbpScratchReg")
        }
        val fullBleedConfigParamsField = classDefBy(fbpConfigFieldRef.type).instanceFields.firstOrNull { f ->
            f.type == "Lcom/reddit/fullbleedplayer/data/MediaDataSource\$Params;"
        } ?: throw PatchException("Missing MediaDataSource\$Params field on ${fbpConfigFieldRef.type}")
        val fullBleedParamsKeyField = classDefBy("Lcom/reddit/fullbleedplayer/data/MediaDataSource\$Params;").instanceFields.firstOrNull { f ->
            f.type == "Ljava/lang/String;"
        } ?: throw PatchException("Missing key String field on MediaDataSource\$Params")

        // 9. Attach patch-time interfaces & configure minimal MediaSortExtension bridge stubs.
        mutableClassDefBy(filterValuesClass.type).apply {
            addPatchInterface(FILTER_VALUES_INTERFACE, "patch_mediaSort_getPane", filterValuesPaneField)
            addPatchInterface(FILTER_VALUES_INTERFACE, "patch_mediaSort_getPostTypes", filterValuesPostTypesField)
            addPatchInterface(FILTER_VALUES_INTERFACE, "patch_mediaSort_getQuery", filterValuesQueryField)
            addPatchInterface(
                FILTER_VALUES_INTERFACE,
                "patch_mediaSort_withPostTypes",
                buildCopyWithReplacedFieldSmali(
                    classType = filterValuesClass.type,
                    ctor = filterValuesFullInit,
                    fields = filterValuesConstructorFields,
                    replacedFieldName = filterValuesPostTypesField.name,
                ),
                listOf("Ljava/util/List;"),
            )
        }

        val queryClass = classDefBy("Lcom/reddit/domain/model/search/Query;")
        mutableClassDefBy(queryClass.type).apply {
            addPatchInterface(
                QUERY_INTERFACE,
                "patch_mediaSort_getQuery",
                queryClass.findZeroArgMethod("getQuery", "Ljava/lang/String;"),
            )
            addPatchInterface(
                QUERY_INTERFACE,
                "patch_mediaSort_getSubredditPrefixed",
                queryClass.findZeroArgMethod("getSubredditPrefixed", "Ljava/lang/String;"),
            )
        }

        val trackingCtxParams = trackingContextTwoArgInit.parameterTypes.joinToString("")
        val optionInitParams = dropdownOptionInit.parameterTypes.joinToString("")
        val presInitParams = dropdownPresentationInit.parameterTypes.joinToString("")
        val behaviorInitParams = behaviorInit.parameterTypes.joinToString("")
        val dropdownInitParams = searchDropdownInit.parameterTypes.joinToString("")
        val dropdownPresentationParamType = searchDropdownInit.parameterTypes[1].toString()

        mutableClassDefBy(metadataClass.type).apply {
            addPatchInterface(RESPONSE_METADATA_INTERFACE, "patch_mediaSort_getLocalModifiers", metadataLocalModifiersField)
            addPatchInterface(
                RESPONSE_METADATA_INTERFACE,
                "patch_mediaSort_withLocalModifiers",
                buildCopyWithReplacedFieldSmali(
                    classType = metadataClass.type,
                    ctor = metadataFullInit,
                    fields = metadataConstructorFields,
                    replacedFieldName = metadataLocalModifiersField.name,
                ),
                listOf("Ljava/lang/Object;"),
            )
            addPatchInterface(
                RESPONSE_METADATA_INTERFACE,
                "patch_mediaSort_createFallbackTelemetry",
                """
                const/4 v0, 0x0
                new-instance v1, $trackingContextClassName
                invoke-direct { v1, v0, v0 }, $trackingContextClassName-><init>($trackingCtxParams)V
                new-instance v2, $telemetryClassName
                invoke-direct { v2, v1 }, $telemetryClassName-><init>($trackingContextClassName)V
                return-object v2
                """.trimIndent(),
            )
            addPatchInterface(
                RESPONSE_METADATA_INTERFACE,
                "patch_mediaSort_createDropdownOption",
                """
                new-instance v0, $dropdownOptionClassName
                invoke-direct { v0, p1, p2, p3 }, $dropdownOptionClassName-><init>($optionInitParams)V
                return-object v0
                """.trimIndent(),
                listOf("Ljava/lang/String;", "Ljava/lang/String;", "Z"),
            )
            addPatchInterface(
                RESPONSE_METADATA_INTERFACE,
                "patch_mediaSort_createDropdownPresentation",
                """
                new-instance v0, ${dropdownPresentationClass.type}
                move-object/from16 v1, p1
                move-object/from16 v2, p2
                move-object/from16 v3, p3
                move-object/from16 v4, p4
                move/from16 v5, p5
                invoke-direct/range { v0 .. v5 }, ${dropdownPresentationClass.type}-><init>($presInitParams)V
                return-object v0
                """.trimIndent(),
                listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/util/List;", "Ljava/lang/String;", "Z"),
            )
            addPatchInterface(
                RESPONSE_METADATA_INTERFACE,
                "patch_mediaSort_createFilterBehavior",
                """
                new-instance v0, ${behaviorClass.type}
                move-object/from16 v1, p1
                move-object/from16 v2, p2
                new-instance v3, Ljava/util/ArrayList;
                invoke-direct { v3 }, Ljava/util/ArrayList;-><init>()V
                const/4 v4, 0x0
                new-instance v5, Ljava/util/ArrayList;
                invoke-direct { v5 }, Ljava/util/ArrayList;-><init>()V
                move-object/from16 v6, p3
                check-cast v6, $searchNavTypeClass
                const-string v7, ""
                move-object/from16 v8, p4
                check-cast v8, $telemetryClassName
                const/4 v9, 0x0
                invoke-direct/range { v0 .. v9 }, ${behaviorClass.type}-><init>($behaviorInitParams)V
                return-object v0
                """.trimIndent(),
                listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/Object;", "Ljava/lang/Object;"),
            )
            addPatchInterface(
                RESPONSE_METADATA_INTERFACE,
                "patch_mediaSort_createSearchDropdown",
                """
                new-instance v0, ${searchDropdownClass.type}
                check-cast p2, $dropdownPresentationParamType
                invoke-direct { v0, p1, p2, p3 }, ${searchDropdownClass.type}-><init>($dropdownInitParams)V
                return-object v0
                """.trimIndent(),
                listOf("Ljava/lang/String;", "Ljava/lang/Object;", "Ljava/util/List;"),
            )
        }

        mutableClassDefBy(eventClass.type).apply {
            addPatchInterface(DROPDOWN_EVENT_INTERFACE, "patch_mediaSort_getModifierId", modifierEventIdField)
            addPatchInterface(DROPDOWN_EVENT_INTERFACE, "patch_mediaSort_getBehaviorId", modifierEventBehaviorIdField)
        }

        mutableClassDefBy(behaviorClass.type).addPatchInterface(
            FILTER_BEHAVIOR_INTERFACE,
            "patch_mediaSort_getTelemetry",
            behaviorTelemetryField,
        )

        mutableClassDefBy(vmClass.type).apply {
            addPatchInterface(VIEW_MODEL_INTERFACE, "patch_mediaSort_getController", vmControllerField)
            addPatchInterface(VIEW_MODEL_INTERFACE, "patch_mediaSort_reload", vmReloadMethod)
        }

        mutableClassDefBy(dataSourceClass.type).addPatchInterface(
            PAGING_DATA_SOURCE_INTERFACE,
            "patch_mediaSort_getController",
            dataSourceControllerField,
        )

        mutableClassDefBy(outcomeSuccessClass.type).apply {
            addPatchInterface(OUTCOME_SUCCESS_INTERFACE, "patch_mediaSort_getValue", outcomeSuccessValueField)
            addPatchInterface(
                OUTCOME_SUCCESS_INTERFACE,
                "patch_mediaSort_setValue",
                """
                iput-object p1, p0, ${outcomeSuccessClass.type}->${outcomeSuccessValueField.name}:${outcomeSuccessValueField.type}
                return-void
                """.trimIndent(),
                listOf("Ljava/lang/Object;"),
            )
        }

        mutableClassDefBy(searchResultClass.type).apply {
            addPatchInterface(PAGE_RESULT_INTERFACE, "patch_mediaSort_getFeedElements", pageResultFeedElementsField)
            addPatchInterface(
                PAGE_RESULT_INTERFACE,
                "patch_mediaSort_setFeedElements",
                """
                iput-object p1, p0, ${searchResultClass.type}->${pageResultFeedElementsField.name}:${pageResultFeedElementsField.type}
                return-void
                """.trimIndent(),
                listOf("Ljava/util/List;"),
            )
            addPatchInterface(PAGE_RESULT_INTERFACE, "patch_mediaSort_getAfterId", nextCursorField)
            addPatchInterface(
                PAGE_RESULT_INTERFACE,
                "patch_mediaSort_setAfterId",
                """
                iput-object p1, p0, ${searchResultClass.type}->${nextCursorField.name}:${nextCursorField.type}
                return-void
                """.trimIndent(),
                listOf("Ljava/lang/String;"),
            )
        }

        mutableClassDefBy(mediaElementClass.type).addPatchInterface(
            MEDIA_ELEMENT_INTERFACE,
            "patch_mediaSort_getPost",
            mediaElementPostField,
        )

        mutableClassDefBy(postInfoClass.type).apply {
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getGallery", postGalleryMethod)
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getUrl", postUrlMethod)
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_isVideo", postIsVideoMethod)
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getPostHint", postHintMethod)
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getPreview", postPreviewMethod)
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getMedia", postLinkMediaMethod)
        }

        val linkClass = classDefBy("Lcom/reddit/domain/model/Link;")
        mutableClassDefBy(linkClass.type).apply {
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getGallery", linkClass.findZeroArgMethod("getGallery"))
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getUrl", linkClass.findZeroArgMethod("getUrl", "Ljava/lang/String;"))
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_isVideo", linkClass.findZeroArgMethod("isVideo", "Z"))
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getPostHint", linkClass.findZeroArgMethod("getPostHint", "Ljava/lang/String;"))
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getPreview", linkClass.findZeroArgMethod("getPreview"))
            addPatchInterface(MEDIA_SOURCE_INTERFACE, "patch_mediaSort_getMedia", linkClass.findZeroArgMethod("getMedia"))
        }

        val searchPostClass = classDefBy("Lcom/reddit/domain/model/SearchPost;")
        mutableClassDefBy(searchPostClass.type).addPatchInterface(
            SEARCH_POST_INTERFACE,
            "patch_mediaSort_getLink",
            searchPostClass.findZeroArgMethod("getLink"),
        )

        val postGalleryClass = classDefBy("Lcom/reddit/domain/model/PostGallery;")
        mutableClassDefBy(postGalleryClass.type).addPatchInterface(
            POST_GALLERY_INTERFACE,
            "patch_mediaSort_getItems",
            postGalleryClass.findZeroArgMethod("getItems", "Ljava/util/List;"),
        )

        val previewClass = classDefBy("Lcom/reddit/domain/model/Preview;")
        mutableClassDefBy(previewClass.type).apply {
            addPatchInterface(PREVIEW_INTERFACE, "patch_mediaSort_getImages", previewClass.findZeroArgMethod("getImages", "Ljava/util/List;"))
            addPatchInterface(PREVIEW_INTERFACE, "patch_mediaSort_getRedditVideoPreview", previewClass.findZeroArgMethod("getRedditVideoPreview"))
        }

        val previewImageClass = classDefBy("Lcom/reddit/domain/model/Image;")
        mutableClassDefBy(previewImageClass.type).addPatchInterface(
            PREVIEW_IMAGE_INTERFACE,
            "patch_mediaSort_getVariants",
            previewImageClass.findZeroArgMethod("getVariants"),
        )

        val variantsClass = classDefBy("Lcom/reddit/domain/model/Variants;")
        mutableClassDefBy(variantsClass.type).apply {
            addPatchInterface(VARIANTS_INTERFACE, "patch_mediaSort_getGif", variantsClass.findZeroArgMethod("getGif"))
            addPatchInterface(VARIANTS_INTERFACE, "patch_mediaSort_getMp4", variantsClass.findZeroArgMethod("getMp4"))
        }

        val linkMediaClass = classDefBy("Lcom/reddit/domain/model/LinkMedia;")
        mutableClassDefBy(linkMediaClass.type).addPatchInterface(
            LINK_MEDIA_INTERFACE,
            "patch_mediaSort_getRedditVideo",
            linkMediaClass.findZeroArgMethod("getRedditVideo"),
        )

        val redditVideoClass = classDefBy("Lcom/reddit/domain/model/RedditVideo;")
        mutableClassDefBy(redditVideoClass.type).addPatchInterface(
            REDDIT_VIDEO_INTERFACE,
            "patch_mediaSort_isGif",
            redditVideoClass.findZeroArgMethod("isGif", "Z"),
        )

        mutableClassDefBy(cachedRequestType).addPatchInterface(
            CACHED_REQUEST_INTERFACE,
            "patch_mediaSort_getFilterValues",
            cachedRequestFilterValuesField,
        )
        mutableClassDefBy(searchMediaInitialMethod.definingClass).addPatchInterface(
            SEARCH_MEDIA_DS_INTERFACE,
            "patch_mediaSort_getCacheHolder",
            smCacheHolderRef,
        )
        mutableClassDefBy(smCacheHolderRef.type).addPatchInterface(
            SEARCH_CACHE_HOLDER_INTERFACE,
            "patch_mediaSort_getCacheMap",
            smCacheMapField,
        )
        mutableClassDefBy(fbpConfigFieldRef.type).addPatchInterface(
            FULL_BLEED_CONFIG_INTERFACE,
            "patch_mediaSort_getParams",
            fullBleedConfigParamsField,
        )
        mutableClassDefBy("Lcom/reddit/fullbleedplayer/data/MediaDataSource\$Params;").addPatchInterface(
            PARAMS_INTERFACE,
            "patch_mediaSort_getKey",
            fullBleedParamsKeyField,
        )

        // Patch extension bridge & config stubs (all fit within 0..1 local register v0).
        val extensionClass = mutableClassDefBy(EXTENSION_CLASS)
        patchBooleanConfig(extensionClass, "useReorderMode", useReorder)
        patchExtensionMethod(
            extensionClass,
            "controllerGetValues",
            """
            invoke-interface { p0 }, ${vmControllerClass.type}->$controllerGetValuesMethod()Lcom/reddit/search/domain/model/FilterValues;
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        patchExtensionMethod(
            extensionClass,
            "controllerSetValues",
            """
            check-cast p1, Lcom/reddit/search/domain/model/FilterValues;
            invoke-interface { p0, p1 }, ${vmControllerClass.type}->$controllerSetValuesMethod(Lcom/reddit/search/domain/model/FilterValues;)V
            return-void
            """.trimIndent(),
        )
        val flowType = controllerGetMetadataFlowMethodRef.returnType
        patchExtensionMethod(
            extensionClass,
            "controllerGetMetadataFlow",
            """
            invoke-interface { p0 }, ${vmControllerClass.type}->${controllerGetMetadataFlowMethodRef.name}()$flowType
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        patchExtensionMethod(
            extensionClass,
            "controllerSetMetadata",
            """
            check-cast p1, ${metadataClass.type}
            invoke-interface { p0, p1 }, ${vmControllerClass.type}->$controllerSetMetadataMethod(${metadataClass.type})V
            return-void
            """.trimIndent(),
        )
        val flowClassDef = classDefBy(flowType)
        val flowInvokeOp = if (AccessFlags.INTERFACE.isSet(flowClassDef.accessFlags)) {
            "invoke-interface"
        } else {
            "invoke-virtual"
        }
        patchExtensionMethod(
            extensionClass,
            "readStateFlowValue",
            """
            check-cast p0, $flowType
            $flowInvokeOp { p0 }, $flowType->getValue()Ljava/lang/Object;
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        patchExtensionMethod(
            extensionClass,
            "toImmutableList",
            """
            invoke-static { p0 }, ${immutableHelperRef.definingClass}->${immutableHelperRef.name}(Ljava/lang/Iterable;)${immutableHelperRef.returnType}
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        patchExtensionMethod(
            extensionClass,
            "getModifierId",
            """
            check-cast p0, ${searchDropdownBaseClass.type}
            invoke-virtual { p0 }, ${searchDropdownBaseClass.type}->$modifierIdGetter()Ljava/lang/String;
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        patchExtensionMethod(
            extensionClass,
            "getModifierBehaviors",
            """
            check-cast p0, ${searchDropdownBaseClass.type}
            invoke-virtual { p0 }, ${searchDropdownBaseClass.type}->$modifierBehaviorsGetter()Ljava/util/List;
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        patchExtensionMethod(
            extensionClass,
            "resolveFilterPostType",
            """
            invoke-static { p0 }, Lcom/reddit/search/domain/model/FilterPostType;->valueOf(Ljava/lang/String;)Lcom/reddit/search/domain/model/FilterPostType;
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )
        val navEnumClass = classDefBy(searchNavTypeClass)
        val navField = navEnumClass.staticFields.firstOrNull { f -> f.name == "Replace" && f.type == searchNavTypeClass }
            ?: navEnumClass.staticFields.firstOrNull { f -> f.type == searchNavTypeClass }
            ?: throw PatchException("Missing SearchNavigationType enum constant on $searchNavTypeClass")
        patchExtensionMethod(
            extensionClass,
            "resolveReplaceNavigationType",
            """
            sget-object v0, $searchNavTypeClass->${navField.name}:$searchNavTypeClass
            return-object v0
            """.trimIndent(),
        )

        // 10. Inject hooks in reverse index order per method so indices never shift.

        // Hook A (in getPagedData): inject onEmitResponseMetadata right before FilterController sets metadata.
        pagedDataMethod.addInstructions(
            setMetadataCallIdx,
            """
            invoke-static { v$emitCtrlReg, v$emitMetaReg }, $EXTENSION_CLASS->onEmitResponseMetadata(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object v$emitMetaReg
            check-cast v$emitMetaReg, ${metadataClass.type}
            """.trimIndent(),
        )

        // Hook B (in getPagedData): prevent premature Response.Empty when filtered page 1 is empty but nextCursor != null
        pagedDataMethod.addInstructions(
            emptyMoveIdx + 1,
            """
            if-eqz v$isEmptyReg, :morphe_keep_empty_flag
            move-object v$isEmptyReg, v${searchResultPair.first}
            check-cast v$isEmptyReg, ${searchResultClass.type}
            iget-object v$isEmptyReg, v$isEmptyReg, ${searchResultClass.type}->${nextCursorField.name}:Ljava/lang/String;
            invoke-static { v$emitCtrlReg, v$isEmptyReg }, $EXTENSION_CLASS->shouldTreatPageAsNonEmpty(Ljava/lang/Object;Ljava/lang/String;)Z
            move-result v$isEmptyReg
            xor-int/lit8 v$isEmptyReg, v$isEmptyReg, 0x1
            :morphe_keep_empty_flag
            """.trimIndent(),
        )

        // Hook B0 (in getPagedData): if Filter mode emptied the current page while nextCursor != null,
        // fetch subsequent pages cleanly across coroutine suspensions until matches are found or limit reached.
        // Replace outcomeCastIdx with nop so both the resume jump and sync path land on :morphe_empty_loop.
        val loopBoolReg = pageStartReg + 1
        val arg1Reg = pageStartReg + 1
        val arg2Reg = pageStartReg + 2
        val arg3Reg = pageStartReg + 3
        val isFirstParamReg = pageStartReg + 4
        val forceParamReg = pageStartReg + 5
        val pageCallParams = getPageCallRef.parameterTypes.joinToString("")
        val i0FieldDescriptor = "${i0FieldRef.definingClass}->${i0FieldRef.name}:${i0FieldRef.type}"
        pagedDataMethod.addInstructions(
            outcomeCastIdx + 1,
            """
            :morphe_empty_loop
            invoke-static { v$emitCtrlReg, v$pageContReg, v$origIsFirstReg, v$pageOutcomeReg }, $EXTENSION_CLASS->shouldFetchNextPageForEmptyFilter(Ljava/lang/Object;Ljava/lang/Object;ZLjava/lang/Object;)Z
            move-result v$loopBoolReg
            if-eqz v$loopBoolReg, :morphe_empty_loop_done
            iput v$origIsFirstReg, v$pageContReg, $i0FieldDescriptor
            const/4 v$isFirstParamReg, 0x0
            const/4 v$forceParamReg, 0x0
            invoke-interface { v$emitCtrlReg }, ${filterValuesGetterRef.definingClass}->${filterValuesGetterRef.name}()${filterValuesGetterRef.returnType}
            move-result-object v$arg1Reg
            invoke-static { v$emitCtrlReg, v$arg1Reg }, $EXTENSION_CLASS->applyFilterValuesForMedia(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object v$arg1Reg
            check-cast v$arg1Reg, Lcom/reddit/search/domain/model/FilterValues;
            invoke-interface { v$emitCtrlReg }, ${searchContextGetterRef.definingClass}->${searchContextGetterRef.name}()${searchContextGetterRef.returnType}
            move-result-object v$arg2Reg
            invoke-interface { v$emitCtrlReg }, ${requestParamsGetterRef.definingClass}->${requestParamsGetterRef.name}()${requestParamsGetterRef.returnType}
            move-result-object v$arg3Reg
            move-object/from16 v$pageStartReg, v$thisParamReg
            invoke-virtual/range { v$pageStartReg .. v$pageContReg }, ${getPageCallRef.definingClass}->${getPageCallRef.name}($pageCallParams)${getPageCallRef.returnType}
            move-result-object v$pageOutcomeReg
            if-ne v$pageOutcomeReg, v$suspendedReg, :morphe_empty_sync
            return-object v$suspendedReg
            :morphe_empty_sync
            iget v$origIsFirstReg, v$pageContReg, $i0FieldDescriptor
            goto :morphe_empty_loop
            :morphe_empty_loop_done
            check-cast v$pageOutcomeReg, $outcomeCastType
            """.trimIndent(),
        )
        pagedDataMethod.replaceInstruction(outcomeCastIdx, "nop")

        // Hook C (in getPagedData): apply FilterValues.postTypes right after reading FilterController values.
        pagedDataMethod.addInstructions(
            filterValuesMoveIdx + 1,
            """
            invoke-static { v$getValuesReg, v$filterValuesReg }, $EXTENSION_CLASS->applyFilterValuesForMedia(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object v$filterValuesReg
            check-cast v$filterValuesReg, Lcom/reddit/search/domain/model/FilterValues;
            """.trimIndent(),
        )

        // Hook D2 (in mapDynamicComponentsElements): also filter/reorder RowComponent SearchDynamicMediaElement lists.
        if (rowContainerInitIdx >= 0) {
            val rowInitInsn = mapInsns[rowContainerInitIdx] as FiveRegisterInstruction
            val rowInitRef = (rowInitInsn as ReferenceInstruction).reference as MethodReference
            val rowTitleReg = rowInitInsn.registerD
            val rowListReg = rowInitInsn.registerE
            val rowTelemetryReg = rowInitInsn.registerF
            val rowTargetReg = rowInitInsn.registerC
            val rowParams = rowInitRef.parameterTypes.joinToString("")
            mapElementsMethod.addInstruction(
                rowContainerInitIdx + 1,
                "invoke-direct { v$rowTargetReg, v$rowTitleReg, v$rowListReg, v$rowTelemetryReg }, ${rowInitRef.definingClass}-><init>($rowParams)V",
            )
            mapElementsMethod.replaceInstruction(
                rowContainerInitIdx,
                "invoke-static { v$dataSourceSelfReg, v$rowListReg }, $EXTENSION_CLASS->processMediaItems(Ljava/lang/Object;Ljava/util/List;)V",
            )
        }

        // Hook D (in mapDynamicComponentsElements): replace addAll in-place (preserving loop-exit branch label
        // on addAllIdx) and emit the original List.addAll immediately after processMediaItems.
        mapElementsMethod.addInstruction(
            addAllIdx + 1,
            "invoke-interface { v$addAllReceiverReg, v$mediaListReg }, Ljava/util/List;->addAll(Ljava/util/Collection;)Z",
        )
        mapElementsMethod.replaceInstruction(
            addAllIdx,
            "invoke-static { v$dataSourceSelfReg, v$mediaListReg }, $EXTENSION_CLASS->processMediaItems(Ljava/lang/Object;Ljava/util/List;)V",
        )

        // Hook E (in event collector emit): intercept synthetic dropdown clicks cleanly.
        val vmReg = findViewModelRegisterAt(collectorInsns, branchAfterInstanceOfIdx, collectorViewModelField)
        collectorMethod.addInstructions(
            branchAfterInstanceOfIdx,
            """
            invoke-static { v$vmReg, v$eventObjReg }, $EXTENSION_CLASS->handleModifierEvent(Ljava/lang/Object;Ljava/lang/Object;)Z
            move-result v$eventResultReg
            if-eqz v$eventResultReg, :morphe_continue_event
            sget-object v$eventResultReg, Lkotlin/Unit;->${unitReturnSget.name}:${unitReturnSget.type}
            return-object v$eventResultReg
            :morphe_continue_event
            """.trimIndent(),
        )

        // Hook F1 (in SearchMediaDataSource initial load): filter CachedMediaRequest.posts before building links.
        searchMediaInitialMethod.addInstructions(
            smListIterIdx + 1,
            """
            move-result-object v$smPostsListReg
            invoke-interface { v$smPostsListReg }, Ljava/util/List;->iterator()Ljava/util/Iterator;
            """.trimIndent(),
        )
        searchMediaInitialMethod.replaceInstruction(
            smListIterIdx,
            "invoke-static { v$smSaveCacheReg, v$smPostsListReg }, $EXTENSION_CLASS->filterFullBleedSearchPosts(Ljava/lang/Object;Ljava/util/List;)Ljava/util/ArrayList;",
        )
        searchMediaInitialMethod.addInstruction(smCheckCastIdx + 1, "move-object v$smSaveCacheReg, v$smCacheReg")
        searchMediaInitialMethod.addInstruction(0, "const/4 v$smSaveCacheReg, 0x0")

        // Hook F3 (in FullBleedDataSource.loadMoreInternal): keep SearchMediaDataSource when Filter mode is active
        // so Search exhaustion does not switch to unfiltered RecommendedMediaDataSource videos.
        fbpLoadMoreMethod.addInstructions(
            fbpMoveEqualIdx + 1,
            """
            if-nez v$fbpBoolReg, :morphe_keep_fallback_result
            iget-object v$fbpBoolReg, v$fbpThisReg, ${fbpActiveSourceRef.definingClass}->${fbpActiveSourceRef.name}:${fbpActiveSourceRef.type}
            iget-object v$fbpScratchReg, v$fbpThisReg, ${fbpConfigFieldRef.definingClass}->${fbpConfigFieldRef.name}:${fbpConfigFieldRef.type}
            invoke-static { v$fbpBoolReg, v$fbpScratchReg }, $EXTENSION_CLASS->shouldKeepSearchDataSource(Ljava/lang/Object;Ljava/lang/Object;)Z
            move-result v$fbpBoolReg
            :morphe_keep_fallback_result
            """.trimIndent(),
        )

        // Hook F2 (in SearchMediaDataSource paginated fetch): filter fetched SearchPosts before building links.
        searchMediaFetchMethod.addInstructions(
            smNewListBeforeLinkLoopIdx + 1,
            """
            move-result-object v$smFetchPostsReg
            new-instance v${(smFetchInsns[smNewListBeforeLinkLoopIdx] as OneRegisterInstruction).registerA}, Ljava/util/ArrayList;
            """.trimIndent(),
        )
        searchMediaFetchMethod.replaceInstruction(
            smNewListBeforeLinkLoopIdx,
            "invoke-static { v$smFetchCacheReg, v$smFetchPostsReg }, $EXTENSION_CLASS->filterFullBleedSearchPosts(Ljava/lang/Object;Ljava/util/List;)Ljava/util/ArrayList;",
        )
    }
}

private fun ClassDef.findZeroArgMethod(
    name: String,
    returnType: String? = null,
): Method = methods.firstOrNull { m ->
    m.parameters.isEmpty() && m.name == name && (returnType == null || m.returnType == returnType)
} ?: throw PatchException("Missing method $name on $type")

private fun insnReadsOrWritesRegister(insn: Instruction, reg: Int): Boolean {
    if (insn is OneRegisterInstruction && insn.registerA == reg) return true
    if (insn is TwoRegisterInstruction && (insn.registerA == reg || insn.registerB == reg)) return true
    if (insn is FiveRegisterInstruction) {
        val count = insn.registerCount
        if (count >= 1 && insn.registerC == reg) return true
        if (count >= 2 && insn.registerD == reg) return true
        if (count >= 3 && insn.registerE == reg) return true
        if (count >= 4 && insn.registerF == reg) return true
        if (count >= 5 && insn.registerG == reg) return true
    }
    if (insn is RegisterRangeInstruction &&
        reg in insn.startRegister until (insn.startRegister + insn.registerCount)
    ) {
        return true
    }
    return false
}

private fun patchExtensionMethod(
    extClass: MutableClass,
    methodName: String,
    smali: String,
) {
    val method = extClass.methods.firstOrNull { m -> m.name == methodName }
        ?: throw PatchException("Extension bridge method not found: $methodName")
    method.addInstructions(0, smali)
}

private fun patchBooleanConfig(
    extClass: MutableClass,
    methodName: String,
    value: Boolean,
) {
    val literal = if (value) "0x1" else "0x0"
    patchExtensionMethod(
        extClass,
        methodName,
        """
        const/4 v0, $literal
        return v0
        """.trimIndent(),
    )
}

private fun buildCopyWithReplacedFieldSmali(
    classType: String,
    ctor: Method,
    fields: List<FieldReference>,
    replacedFieldName: String,
): String {
    if (fields.size + 2 > 16) {
        throw PatchException("Too many constructor fields for 4-bit iget on $classType: ${fields.size}")
    }
    val sb = StringBuilder()
    sb.appendLine("new-instance v0, $classType")
    fields.forEachIndexed { idx, field ->
        val reg = idx + 1
        if (field.name == replacedFieldName) {
            sb.appendLine("move-object/from16 v$reg, p1")
            sb.appendLine("check-cast v$reg, ${field.type}")
        } else {
            val opcode = when (field.type) {
                "Z" -> "iget-boolean"
                "B" -> "iget-byte"
                "S" -> "iget-short"
                "C" -> "iget-char"
                "I", "F" -> "iget"
                else -> "iget-object"
            }
            sb.appendLine("$opcode v$reg, p0, $classType->${field.name}:${field.type}")
        }
    }
    val params = ctor.parameterTypes.joinToString("")
    sb.appendLine("invoke-direct/range { v0 .. v${fields.size} }, $classType-><init>($params)V")
    sb.appendLine("return-object v0")
    return sb.toString().trimEnd()
}

private fun findDropdownOptionClassName(presentationClass: String): String {
    var resolved: String? = null
    classDefForEach { classDef ->
        if (resolved != null) return@classDefForEach
        classDef.methods.forEach { method ->
            if (resolved != null) return@forEach
            val insns = method.implementation?.instructions?.toList() ?: return@forEach
            val hasPresentationCast = insns.any { insn ->
                insn.opcode == Opcode.CHECK_CAST &&
                    ((insn as? ReferenceInstruction)?.reference as? TypeReference)?.type == presentationClass
            }
            if (hasPresentationCast) {
                insns.forEach { insn ->
                    if (insn.opcode == Opcode.CHECK_CAST) {
                        val type = ((insn as ReferenceInstruction).reference as TypeReference).type
                        if (type != presentationClass && type.startsWith("L")) {
                            val candidate = classDefByOrNull(type) ?: return@forEach
                            if (candidate.instanceFields.count() == 3 &&
                                candidate.instanceFields.count { f -> f.type == "Ljava/lang/String;" } == 2 &&
                                candidate.instanceFields.count { f -> f.type == "Z" } == 1
                            ) {
                                resolved = type
                                return@forEach
                            }
                        }
                    }
                }
            }
        }
    }
    return resolved ?: throw PatchException("Could not resolve DropdownOption class")
}

private fun extractIgetObjectFieldsInOrder(
    method: Method,
    definingClass: String,
): List<FieldReference> {
    val insns = method.implementation?.instructions ?: return emptyList()
    val fields = mutableListOf<FieldReference>()
    for (insn in insns) {
        if (insn.opcode == Opcode.IGET_OBJECT) {
            val ref = (insn as ReferenceInstruction).reference as FieldReference
            if (ref.definingClass == definingClass && fields.none { it.name == ref.name }) {
                fields.add(ref)
            }
        }
    }
    return fields
}

private fun resolvePostMediaGetters(
    postInfoClass: ClassDef,
    gifCheckMethod: Method,
): Triple<Method, Method, Method> {
    var result: Triple<Method, Method, Method>? = null
    val postInfoType = postInfoClass.type
    classDefForEach { classDef ->
        if (result != null) return@classDefForEach
        classDef.methods.forEach { method ->
            if (result != null) return@forEach
            if (method.parameters.size == 1 &&
                method.parameterTypes[0].toString() == postInfoType &&
                method.returnType == "Z"
            ) {
                val insns = method.implementation?.instructions?.toList() ?: return@forEach
                val hasGifCall = insns.any { insn ->
                    insn.opcode == Opcode.INVOKE_VIRTUAL &&
                        ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { mr ->
                            mr.definingClass == gifCheckMethod.definingClass &&
                                mr.name == gifCheckMethod.name &&
                                mr.parameterTypes.size == 4
                        } == true
                }
                if (!hasGifCall) return@forEach

                val boolCalls = mutableListOf<String>()
                val stringCalls = mutableListOf<String>()
                for (insn in insns) {
                    if (insn.opcode == Opcode.INVOKE_VIRTUAL) {
                        val ref = (insn as ReferenceInstruction).reference as MethodReference
                        if (ref.definingClass == postInfoType && ref.parameterTypes.isEmpty()) {
                            when (ref.returnType) {
                                "Z" -> boolCalls.add(ref.name)
                                "Ljava/lang/String;" -> stringCalls.add(ref.name)
                            }
                        }
                    }
                }
                val isVideoName = boolCalls.firstOrNull()
                    ?: throw PatchException("Missing isVideo getter in media check method")
                val distinctStrings = stringCalls.distinct()
                if (distinctStrings.size < 2) {
                    throw PatchException("Expected url and postHint getters, found: $distinctStrings")
                }
                result = Triple(
                    postInfoClass.findZeroArgMethod(isVideoName, "Z"),
                    postInfoClass.findZeroArgMethod(distinctStrings[0], "Ljava/lang/String;"),
                    postInfoClass.findZeroArgMethod(distinctStrings[1], "Ljava/lang/String;"),
                )
                return@forEach
            }
        }
    }
    return result ?: throw PatchException(
        "Could not locate SearchMediaPostCheck method using ${gifCheckMethod.definingClass}->${gifCheckMethod.name}",
    )
}

private fun extractFieldsAfterStrings(
    method: Method,
    labels: List<String>,
): Map<String, FieldReference> {
    val insns = method.implementation?.instructions?.toList() ?: return emptyMap()
    val result = mutableMapOf<String, FieldReference>()
    for (i in insns.indices) {
        val insn = insns[i]
        if (insn.opcode == Opcode.CONST_STRING || insn.opcode == Opcode.CONST_STRING_JUMBO) {
            val str = ((insn as ReferenceInstruction).reference as StringReference).string
            if (str in labels) {
                for (j in (i + 1) until minOf(insns.size, i + 8)) {
                    val next = insns[j]
                    if (next.opcode == Opcode.IGET_OBJECT || next.opcode == Opcode.IGET_BOOLEAN) {
                        val ref = (next as ReferenceInstruction).reference as FieldReference
                        if (ref.definingClass == method.definingClass) {
                            result[str] = ref
                            break
                        }
                    }
                }
            }
        }
    }
    return result
}

private fun extractConstructorFields(
    ctor: Method,
    expectedCount: Int,
): List<FieldReference> {
    val insns = ctor.implementation?.instructions?.toList()
        ?: throw PatchException("Constructor has no implementation: ${ctor.definingClass}")
    val fields = mutableListOf<FieldReference>()
    for (insn in insns) {
        if (insn.opcode == Opcode.IPUT_OBJECT || insn.opcode == Opcode.IPUT_BOOLEAN ||
            insn.opcode == Opcode.IPUT || insn.opcode == Opcode.IPUT_WIDE
        ) {
            val ref = (insn as ReferenceInstruction).reference as FieldReference
            if (ref.definingClass == ctor.definingClass && fields.none { it.name == ref.name }) {
                fields.add(ref)
            }
        }
    }
    if (fields.size < expectedCount) {
        throw PatchException(
            "Expected at least $expectedCount fields in ${ctor.definingClass}.<init>, found ${fields.size}",
        )
    }
    return fields.take(expectedCount)
}

private fun findFieldBeforeString(
    method: Method,
    definingClass: String,
    fieldType: String,
    markerString: String,
): FieldReference? {
    val insns = method.implementation?.instructions?.toList() ?: return null
    val strIdx = insns.indexOfFirst { insn ->
        (insn.opcode == Opcode.CONST_STRING || insn.opcode == Opcode.CONST_STRING_JUMBO) &&
            ((insn as ReferenceInstruction).reference as StringReference).string == markerString
    }
    if (strIdx < 0) return null
    for (i in strIdx downTo maxOf(0, strIdx - 12)) {
        val insn = insns[i]
        if (insn.opcode == Opcode.IGET_OBJECT) {
            val ref = (insn as ReferenceInstruction).reference as FieldReference
            if (ref.definingClass == definingClass && ref.type == fieldType) {
                return ref
            }
        }
    }
    return null
}

private fun findFieldOnClassInMethod(
    method: Method,
    definingClass: String,
    fieldType: String?,
): FieldReference? {
    val insns = method.implementation?.instructions ?: return null
    for (insn in insns) {
        if (insn.opcode == Opcode.IGET_OBJECT) {
            val ref = (insn as ReferenceInstruction).reference as FieldReference
            if (ref.definingClass == definingClass &&
                (fieldType == null || ref.type == fieldType) &&
                ref.name.isNotEmpty()
            ) {
                if (definingClass == "Lcom/reddit/search/combined/ui/CombinedSearchResultsViewModel;" &&
                    !ref.type.startsWith("L")
                ) {
                    continue
                }
                return ref
            }
        }
    }
    return null
}

private fun findViewModelRegisterAt(
    insns: List<Instruction>,
    beforeIdx: Int,
    vmFieldName: String,
): Int {
    for (i in minOf(beforeIdx, insns.size - 1) downTo 0) {
        val insn = insns[i]
        if (insn.opcode == Opcode.IGET_OBJECT) {
            val ref = (insn as ReferenceInstruction).reference as FieldReference
            if (ref.name == vmFieldName &&
                ref.type == "Lcom/reddit/search/combined/ui/CombinedSearchResultsViewModel;"
            ) {
                return (insn as TwoRegisterInstruction).registerA
            }
        }
    }
    throw PatchException("Could not find ViewModel register before index $beforeIdx")
}
