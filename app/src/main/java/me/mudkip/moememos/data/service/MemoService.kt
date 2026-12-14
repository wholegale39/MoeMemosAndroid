package me.mudkip.moememos.data.service

import com.skydoves.sandwich.ApiResponse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.model.SyncStatus
import me.mudkip.moememos.data.repository.AbstractMemoRepository
import me.mudkip.moememos.data.repository.SyncingRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class MemoService @Inject constructor(
    private val accountService: AccountService,
) {
    private var lastSyncTime = 0L
    private val syncThreshold = 5000L
    private val syncMutex = Mutex()

    suspend fun getRepository(): AbstractMemoRepository {
        return accountService.getRepository()
    }

    val syncStatus: Flow<SyncStatus> = accountService.currentAccount.flatMapLatest {
        accountService.getRepository().syncStatus
    }

    val memos: Flow<List<MemoEntity>> = accountService.currentAccount.flatMapLatest {
        accountService.getRepository().observeMemos()
    }

    val trashedMemos: Flow<List<MemoEntity>> = accountService.currentAccount.flatMapLatest {
        accountService.getRepository().observeTrashedMemos()
    }

    suspend fun sync(force: Boolean): ApiResponse<Unit> {
        return syncMutex.withLock {
            val now = System.currentTimeMillis()
            if (!force && (now - lastSyncTime) <= syncThreshold) {
                return@withLock ApiResponse.Success(Unit)
            }

            val repo = getRepository()
            val result = repo.sync()
            if (result is ApiResponse.Success) {
                lastSyncTime = now
            }
            result
        }
    }

    /**
     * Wipes the local mirror and re-downloads it. Only available for cloud accounts;
     * local accounts have no remote to rebuild from.
     */
    suspend fun rebuildFromRemote(): ApiResponse<Unit> {
        return syncMutex.withLock {
            val repo = getRepository()
            if (repo !is SyncingRepository) {
                return@withLock ApiResponse.Failure.Exception(
                    UnsupportedOperationException("rebuildFromRemote requires a cloud account")
                )
            }
            val result = repo.rebuildFromRemote()
            if (result is ApiResponse.Success) {
                lastSyncTime = System.currentTimeMillis()
            }
            result
        }
    }
}
