package me.mudkip.moememos.data.repository

import com.skydoves.sandwich.ApiResponse
import com.skydoves.sandwich.getOrNull
import com.skydoves.sandwich.mapSuccess
import com.skydoves.sandwich.onSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import me.mudkip.moememos.data.api.MemosV1Api
import me.mudkip.moememos.data.api.MemoRefDto
import me.mudkip.moememos.data.api.MemoRelationDto
import me.mudkip.moememos.data.api.MemosV1CreateMemoRequest
import me.mudkip.moememos.data.api.MemosV1Memo
import me.mudkip.moememos.data.api.MemosV1Resource
import me.mudkip.moememos.data.api.MemosV1State
import me.mudkip.moememos.data.api.SetMemoRelationItem
import me.mudkip.moememos.data.api.SetMemoRelationsRequest
import me.mudkip.moememos.data.api.MemosVisibility
import me.mudkip.moememos.data.api.UpdateMemoRequest
import me.mudkip.moememos.data.constant.MoeMemosException
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.Memo
import me.mudkip.moememos.data.model.MemoRelation
import me.mudkip.moememos.data.model.RelationType
import me.mudkip.moememos.data.model.MemoVisibility
import me.mudkip.moememos.data.model.Resource
import me.mudkip.moememos.data.model.User
import okhttp3.MediaType
import java.time.Instant

private const val PAGE_SIZE = 200

/** The only relation type `SetMemoRelations` accepts since Memos 0.31. */
private const val RELATION_TYPE_REFERENCE = "REFERENCE"

private fun asResourceName(name: String): String =
    if (name.startsWith("memos/")) name else "memos/$name"

class MemosV1Repository(
    private val memosApi: MemosV1Api,
    private val account: Account.MemosV1
): RemoteRepository() {
    private val remoteUserIdentifier = account.info.remoteIdentifier

    private fun convertResource(resource: MemosV1Resource): Resource {
        return Resource(
            remoteId = requireNotNull(resource.name),
            date = resource.createTime ?: Instant.now(),
            filename = resource.filename ?: "",
            uri = resource.uri(account.info.host).toString(),
            mimeType = resource.type
        )
    }

    private fun convertMemo(memo: MemosV1Memo): Memo {
        return Memo(
            remoteId = memo.name,
            content = memo.content ?: "",
            date = memo.createTime ?: Instant.now(),
            pinned = memo.pinned ?: false,
            visibility = memo.visibility?.toMemoVisibility() ?: MemoVisibility.PRIVATE,
            resources = memo.attachments?.map { convertResource(it) } ?: emptyList(),
            tags = emptyList(),
            archived = memo.state == MemosV1State.ARCHIVED,
            updatedAt = memo.updateTime,
            relations = memo.relations?.mapNotNull { dto -> convertRelation(dto) } ?: emptyList()
        )
    }

    /**
     * Maps a relation DTO to the app model.
     *
     * Memos 26.x returns `MemoRef{name, snippet}` instead of a full memo, so the
     * related memo object is no longer available here; consumers resolve it from
     * the local store by [MemoRelation.relatedMemoName].
     */
    private fun convertRelation(dto: MemoRelationDto): MemoRelation? {
        val name = dto.relatedName() ?: return null
        return MemoRelation(
            relatedMemoName = name,
            type = relationTypeFromString(dto.type),
            memo = null
        )
    }

    private suspend fun listMemosByFilter(state: MemosV1State, filter: String): ApiResponse<List<Memo>> {
        var nextPageToken = ""
        val memos = arrayListOf<Memo>()

        do {
            val resp = memosApi.listMemos(PAGE_SIZE, nextPageToken, state, filter)
                .onSuccess { nextPageToken = data.nextPageToken.orEmpty() }
                .mapSuccess { this.memos.filter { it.parent.isNullOrEmpty() }.map { convertMemo(it) } }
            if (resp is ApiResponse.Success) {
                memos.addAll(resp.data)
            } else {
                return resp
            }
        } while (nextPageToken.isNotEmpty())
        return ApiResponse.Success(memos)
    }

    private fun getId(identifier: String): String {
        return identifier.substringBefore('|').substringAfterLast('/')
    }

    private fun getName(identifier: String): String {
        return identifier.substringBefore('|')
    }

    private suspend fun listCurrentUserMemos(state: MemosV1State): ApiResponse<List<Memo>> {
        return listMemosByFilter(state, "creator == \"$remoteUserIdentifier\"")
    }

    override suspend fun listMemos(): ApiResponse<List<Memo>> {
        return listCurrentUserMemos(MemosV1State.NORMAL)
    }

    override suspend fun listArchivedMemos(): ApiResponse<List<Memo>> {
        return listCurrentUserMemos(MemosV1State.ARCHIVED)
    }

    override suspend fun listWorkspaceMemos(
        pageSize: Int,
        pageToken: String?
    ): ApiResponse<Pair<List<Memo>, String?>> {
        val resp = memosApi.listMemos(pageSize, pageToken, filter = "visibility in [\"PUBLIC\", \"PROTECTED\"]")
        if (resp !is ApiResponse.Success) {
            return resp.mapSuccess { emptyList<Memo>() to null }
        }
        val users = resp.data.memos.mapNotNull { it.creator }.map { getId(it) }.toSet()
        val userResp = coroutineScope {
            users.map { userId ->
                async { memosApi.getUser(userId).getOrNull() }
            }.awaitAll()
        }.filterNotNull()
        val userMap = mapOf(*userResp.map { user -> user.name to user }.toTypedArray())

        return resp
            .mapSuccess { this.memos.filter { it.parent.isNullOrEmpty() }.map {
                convertMemo(it).copy(
                    creator = it.creator?.let { creator ->
                        userMap[creator]?.let { user ->
                            User(
                                user.name,
                                user.displayName ?: user.username,
                                user.createTime ?: Instant.now()
                            )
                        }
                    }
                )
            } to this.nextPageToken?.ifEmpty { null } }
    }

    override suspend fun createMemo(
        content: String,
        visibility: MemoVisibility,
        resourceRemoteIds: List<String>,
        tags: List<String>?,
        createdAt: Instant?
    ): ApiResponse<Memo> {
        val resp = memosApi.createMemo(
            MemosV1CreateMemoRequest(
                content = content,
                visibility = MemosVisibility.fromMemoVisibility(visibility),
                attachments = resourceRemoteIds.map { MemosV1Resource(name = getName(it)) },
                createTime = createdAt
            )
        )
            .mapSuccess { convertMemo(this) }
        return resp
    }

    override suspend fun updateMemo(
        remoteId: String,
        content: String?,
        resourceRemoteIds: List<String>?,
        visibility: MemoVisibility?,
        tags: List<String>?,
        pinned: Boolean?,
        archived: Boolean?
    ): ApiResponse<Memo> {
        val resp = memosApi.updateMemo(getId(remoteId), UpdateMemoRequest(
            content = content,
            visibility = visibility?.let { MemosVisibility.fromMemoVisibility(it) },
            pinned = pinned,
            state = archived?.let { isArchived -> if (isArchived) MemosV1State.ARCHIVED else MemosV1State.NORMAL },
            updateTime = Instant.now(),
            attachments = resourceRemoteIds?.map { MemosV1Resource(name = getName(it)) }
        )).mapSuccess { convertMemo(this) }
        return resp
    }

    override suspend fun deleteMemo(remoteId: String): ApiResponse<Unit> {
        return memosApi.deleteMemo(getId(remoteId))
    }

    override suspend fun listResources(): ApiResponse<List<Resource>> {
        return memosApi.listResources().mapSuccess { this.attachments.map { convertResource(it) } }
    }

    override suspend fun createResource(
        filename: String,
        type: MediaType?,
        contentLength: Long?,
        openInputStream: () -> java.io.InputStream,
        memoRemoteId: String?
    ): ApiResponse<Resource> {
        val requestBody = StreamingBase64JsonRequestBody(
            filename = filename,
            type = type?.toString() ?: "application/octet-stream",
            memo = memoRemoteId?.let { getName(it) },
            contentLength = contentLength,
            openInputStream = openInputStream
        )
        return memosApi.createResource(requestBody).mapSuccess { convertResource(this) }
    }

    override suspend fun deleteResource(remoteId: String): ApiResponse<Unit> {
        return memosApi.deleteResource(getId(remoteId))
    }

    override suspend fun getRelations(remoteId: String): ApiResponse<List<MemoRelation>> {
        return memosApi.listMemoRelations(getId(remoteId)).mapSuccess {
            this.relations.mapNotNull { dto -> convertRelation(dto) }
        }
    }

    override suspend fun setRelations(remoteId: String, relations: List<MemoRelation>): ApiResponse<Unit> {
        val mine = "memos/${getId(remoteId)}"
        val body = SetMemoRelationsRequest(
            name = mine,
            relations = relations
                // 26.x rejects anything but REFERENCE here: comments became
                // memos with a `parent`, not relations.
                .filter { it.type == RelationType.REFERENCE }
                .map { relation ->
                    SetMemoRelationItem(
                        memo = MemoRefDto(name = mine),
                        relatedMemo = MemoRefDto(name = asResourceName(relation.relatedMemoName)),
                        type = RELATION_TYPE_REFERENCE
                    )
                }
        )
        return memosApi.setMemoRelations(getId(remoteId), body).mapSuccess { Unit }
    }

    override suspend fun getCurrentUser(): ApiResponse<User> {
        val resp = memosApi.getCurrentUser().mapSuccess {
            if (user == null) {
                throw MoeMemosException.notLogin
            }
            User(
                user.name,
                user.displayName ?: user.username,
                user.createTime ?: Instant.now(),
                avatarUrl = user.avatarUrl
            )
        }
        if (resp !is ApiResponse.Success) {
            return resp
        }

        // Graceful degradation: getUserSetting may fail on some Memos versions
        // (e.g. canary/main with user resource name changes). Don't block login
        // for a non-critical setting — fall back to PRIVATE default.
        val settingResp = memosApi.getUserSetting(getId(resp.data.identifier))
        if (settingResp is ApiResponse.Success) {
            return settingResp.mapSuccess {
                resp.data.copy(
                    defaultVisibility = generalSetting?.memoVisibility?.toMemoVisibility() ?: MemoVisibility.PRIVATE
                )
            }
        }
        // getUserSetting failed — return user with default visibility instead of failing
        return ApiResponse.Success(resp.data)
    }
}

internal fun relationTypeFromString(value: String?): RelationType {
    return when (value?.uppercase()) {
        "RELATION_TYPE_REFERENCE", "REFERENCE" -> RelationType.REFERENCE
        "RELATION_TYPE_COMMENT", "COMMENT" -> RelationType.COMMENT
        "RELATION_TYPE_ATTACHMENT", "ATTACHMENT" -> RelationType.ATTACHMENT
        else -> RelationType.UNSPECIFIED
    }
}

internal fun relationTypeToString(type: RelationType): String {
    return when (type) {
        RelationType.REFERENCE -> "RELATION_TYPE_REFERENCE"
        RelationType.COMMENT -> "RELATION_TYPE_COMMENT"
        RelationType.ATTACHMENT -> "RELATION_TYPE_ATTACHMENT"
        RelationType.UNSPECIFIED -> "RELATION_TYPE_UNSPECIFIED"
    }
}
