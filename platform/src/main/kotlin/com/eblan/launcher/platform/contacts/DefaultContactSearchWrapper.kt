/*
 *
 *   Copyright 2023 Einstein Blanco
 *
 *   Licensed under the GNU General Public License v3.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       https://www.gnu.org/licenses/gpl-3.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */
package com.eblan.launcher.platform.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.search.SearchContactItem
import com.eblan.launcher.domain.platform.ContactSearchWrapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class DefaultContactSearchWrapper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : ContactSearchWrapper {
    private val contentResolver = context.contentResolver

    override suspend fun getSearchContactItems(
        query: String,
        maxPeopleResults: Int,
    ): List<SearchContactItem> = withContext(ioDispatcher) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty() || maxPeopleResults <= 0) {
            return@withContext emptyList()
        }

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }

        val cancellationSignal = CancellationSignal()
        val cancellationJob = Job(coroutineContext[Job])
        val completionHandle = cancellationJob.invokeOnCompletion { cause ->
            if (cause != null) {
                cancellationSignal.cancel()
            }
        }

        try {
            if (!isActive) {
                return@withContext emptyList()
            }

            val matchedContacts = queryMatchingContacts(
                query = trimmedQuery,
                maxPeopleResults = maxPeopleResults,
                cancellationSignal = cancellationSignal,
            )
            if (!isActive || matchedContacts.isEmpty()) {
                return@withContext emptyList()
            }

            val contactIdsWithPhone = matchedContacts
                .filter { matchedContact -> matchedContact.hasPhoneNumber }
                .map { matchedContact -> matchedContact.contactId }

            val phoneNumbersByContactId = if (contactIdsWithPhone.isNotEmpty()) {
                queryPrimaryPhoneNumbers(
                    contactIds = contactIdsWithPhone,
                    cancellationSignal = cancellationSignal,
                )
            } else {
                emptyMap()
            }

            if (!isActive) {
                return@withContext emptyList()
            }

            matchedContacts.map { matchedContact ->
                SearchContactItem(
                    contactId = matchedContact.contactId,
                    lookupKey = matchedContact.lookupKey,
                    displayName = matchedContact.displayName,
                    phoneNumber = phoneNumbersByContactId[matchedContact.contactId],
                    photoUri = matchedContact.photoUri,
                )
            }
        } catch (_: OperationCanceledException) {
            emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: SQLiteException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        } finally {
            completionHandle.dispose()
            cancellationJob.complete()
        }
    }

    private suspend fun queryMatchingContacts(
        query: String,
        maxPeopleResults: Int,
        cancellationSignal: CancellationSignal,
    ): List<MatchedContact> {
        val filterUri = Uri.withAppendedPath(
            ContactsContract.Contacts.CONTENT_FILTER_URI,
            Uri.encode(query),
        )
        val matchedContacts = LinkedHashMap<Long, MatchedContact>()

        contentResolver.query(
            filterUri,
            CONTACT_PROJECTION,
            null,
            null,
            CONTACT_SORT_ORDER,
            cancellationSignal,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val lookupKeyIndex = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.LOOKUP_KEY)
            val displayNameIndex =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val photoUriIndex =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
            val hasPhoneNumberIndex =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.HAS_PHONE_NUMBER)

            while (currentCoroutineContext().isActive && matchedContacts.size < maxPeopleResults && cursor.moveToNext()) {
                val contactId = cursor.getLong(idIndex)
                val lookupKey = cursor.getString(lookupKeyIndex)?.trim().orEmpty()
                val displayName = cursor.getString(displayNameIndex)?.trim().orEmpty()
                if (lookupKey.isEmpty() || displayName.isEmpty()) continue

                matchedContacts.putIfAbsent(
                    contactId,
                    MatchedContact(
                        contactId = contactId,
                        lookupKey = lookupKey,
                        displayName = displayName,
                        photoUri = cursor.getString(photoUriIndex)?.takeIf { it.isNotBlank() },
                        hasPhoneNumber = cursor.getInt(hasPhoneNumberIndex) > 0,
                    ),
                )
            }
        }

        return matchedContacts.values.toList()
    }

    private suspend fun queryPrimaryPhoneNumbers(
        contactIds: List<Long>,
        cancellationSignal: CancellationSignal,
    ): Map<Long, String> {
        val placeholders = contactIds.joinToString(separator = ",") { "?" }
        val selection = "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} IN ($placeholders)"
        val selectionArgs = contactIds.map(Long::toString).toTypedArray()
        val phoneNumbersByContactId = mutableMapOf<Long, String>()

        contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            PHONE_PROJECTION,
            selection,
            selectionArgs,
            PHONE_SORT_ORDER,
            cancellationSignal,
        )?.use { cursor ->
            val contactIdIndex =
                cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val numberIndex =
                cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (currentCoroutineContext().isActive && cursor.moveToNext()) {
                val contactId = cursor.getLong(contactIdIndex)
                if (contactId in phoneNumbersByContactId) continue

                val phoneNumber = cursor.getString(numberIndex)?.trim().orEmpty()
                if (phoneNumber.isNotEmpty()) {
                    phoneNumbersByContactId[contactId] = phoneNumber
                }
            }
        }

        return phoneNumbersByContactId
    }

    private data class MatchedContact(
        val contactId: Long,
        val lookupKey: String,
        val displayName: String,
        val photoUri: String?,
        val hasPhoneNumber: Boolean,
    )

    companion object {
        private val CONTACT_PROJECTION = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.HAS_PHONE_NUMBER,
        )

        private const val CONTACT_SORT_ORDER =
            "${ContactsContract.Contacts.STARRED} DESC, ${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"

        private val PHONE_PROJECTION = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )

        private const val PHONE_SORT_ORDER =
            "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC, ${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC"
    }
}
