package `in`.vkvspriyaresidency.register.backup

import android.accounts.Account
import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.BackupPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID

data class DriveBackupFile(
    val id: String,
    val name: String,
    val createdTime: String,
    val sizeBytes: Long
)

class GoogleDriveRestClient(
    private val context: Context,
    private val prefs: BackupPrefs = BackupPrefs(context)
) {
    private val appContext = context.applicationContext

    suspend fun getAccessToken(): String = withContext(Dispatchers.IO) {
        val signedIn = GoogleSignIn.getLastSignedInAccount(appContext)
        val email = signedIn?.email ?: prefs.load().connectedEmail
            ?: throw IllegalStateException("Google account is not connected yet.")
        val account = Account(email, "com.google")
        GoogleAuthUtil.getToken(appContext, account, "oauth2:${AppConstants.DRIVE_SCOPE}")
    }

    suspend fun ensureBackupFolder(token: String): String = withContext(Dispatchers.IO) {
        val cached = prefs.load().driveFolderId
        if (!cached.isNullOrBlank()) {
            // Verify cached folder still exists and is not trashed
            val checkUrl = "https://www.googleapis.com/drive/v3/files/$cached?fields=id,trashed"
            val checkConn = (URL(checkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 15000
                readTimeout = 15000
            }
            if (checkConn.responseCode == 200) {
                val body = checkConn.inputStream.bufferedReader().readText()
                val obj = JSONObject(body)
                if (!obj.optBoolean("trashed", false)) {
                    checkConn.disconnect()
                    return@withContext cached
                }
            }
            checkConn.disconnect()
        }

        val query = "name='${AppConstants.DRIVE_BACKUP_FOLDER_NAME}' " +
            "and mimeType='application/vnd.google-apps.folder' and trashed=false"
        val searchUrl = "https://www.googleapis.com/drive/v3/files?q=" +
            URLEncoder.encode(query, "UTF-8") + "&fields=files(id,name)&pageSize=5"

        val searchConn = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            val code = searchConn.responseCode
            val text = (if (code in 200..299) searchConn.inputStream else searchConn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Drive search failed ($code): $text")
            }
            val files = JSONObject(text).optJSONArray("files")
            if (files != null && files.length() > 0) {
                val existingId = files.getJSONObject(0).getString("id")
                prefs.setDriveFolderId(existingId)
                return@withContext existingId
            }
        } finally {
            searchConn.disconnect()
        }

        // Create folder
        val createUrl = "https://www.googleapis.com/drive/v3/files?fields=id"
        val meta = JSONObject().apply {
            put("name", AppConstants.DRIVE_BACKUP_FOLDER_NAME)
            put("mimeType", "application/vnd.google-apps.folder")
        }.toString()

        val createConn = (URL(createUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            createConn.outputStream.use { it.write(meta.toByteArray(StandardCharsets.UTF_8)) }
            val code = createConn.responseCode
            val text = (if (code in 200..299) createConn.inputStream else createConn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Could not create backup folder ($code): $text")
            }
            val newId = JSONObject(text).getString("id")
            prefs.setDriveFolderId(newId)
            return@withContext newId
        } finally {
            createConn.disconnect()
        }
    }

    suspend fun uploadFile(
        token: String,
        folderId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): String = withContext(Dispatchers.IO) {
        val boundary = "vkv_boundary_${UUID.randomUUID()}"
        val metadataJson = JSONObject().apply {
            put("name", fileName)
            put("mimeType", mimeType)
            put("parents", org.json.JSONArray().put(folderId))
        }.toString()

        val bodyBuffer = ByteArrayOutputStream()
        bodyBuffer.write("--$boundary\r\n".toByteArray(StandardCharsets.UTF_8))
        bodyBuffer.write("Content-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        bodyBuffer.write(metadataJson.toByteArray(StandardCharsets.UTF_8))
        bodyBuffer.write("\r\n--$boundary\r\n".toByteArray(StandardCharsets.UTF_8))
        bodyBuffer.write("Content-Type: $mimeType\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        bodyBuffer.write(bytes)
        bodyBuffer.write("\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8))
        val payload = bodyBuffer.toByteArray()

        val url = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            setFixedLengthStreamingMode(payload.size)
            connectTimeout = 25000
            readTimeout = 30000
        }
        try {
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Drive upload failed ($code): $text")
            }
            return@withContext JSONObject(text).getString("id")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun listJsonBackups(): List<DriveBackupFile> = withContext(Dispatchers.IO) {
        val token = getAccessToken()
        val folderId = ensureBackupFolder(token)
        val query = "'$folderId' in parents and trashed=false and mimeType='application/json'"
        val url = "https://www.googleapis.com/drive/v3/files?q=" +
            URLEncoder.encode(query, "UTF-8") +
            "&orderBy=createdTime%20desc&pageSize=20&fields=files(id,name,createdTime,size)"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Could not list Drive backups ($code): $text")
            }
            val arr = JSONObject(text).optJSONArray("files") ?: return@withContext emptyList()
            val result = ArrayList<DriveBackupFile>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    DriveBackupFile(
                        id = obj.getString("id"),
                        name = obj.optString("name", "backup.json"),
                        createdTime = obj.optString("createdTime", ""),
                        sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L
                    )
                )
            }
            return@withContext result
        } finally {
            conn.disconnect()
        }
    }

    suspend fun ensureSubFolder(
        token: String,
        parentFolderId: String,
        folderName: String
    ): String = withContext(Dispatchers.IO) {
        val safeName = folderName.replace("'", "\\'")
        val query = "name='$safeName' and '$parentFolderId' in parents " +
            "and mimeType='application/vnd.google-apps.folder' and trashed=false"
        val searchUrl = "https://www.googleapis.com/drive/v3/files?q=" +
            URLEncoder.encode(query, "UTF-8") + "&fields=files(id,name)&pageSize=5"

        val searchConn = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            val code = searchConn.responseCode
            val text = (if (code in 200..299) searchConn.inputStream else searchConn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Drive subfolder search failed ($code): $text")
            }
            val files = JSONObject(text).optJSONArray("files")
            if (files != null && files.length() > 0) {
                return@withContext files.getJSONObject(0).getString("id")
            }
        } finally {
            searchConn.disconnect()
        }

        val createUrl = "https://www.googleapis.com/drive/v3/files?fields=id"
        val meta = JSONObject().apply {
            put("name", folderName)
            put("mimeType", "application/vnd.google-apps.folder")
            put("parents", org.json.JSONArray().put(parentFolderId))
        }.toString()

        val createConn = (URL(createUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            createConn.outputStream.use { it.write(meta.toByteArray(StandardCharsets.UTF_8)) }
            val code = createConn.responseCode
            val text = (if (code in 200..299) createConn.inputStream else createConn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Could not create Drive subfolder ($code): $text")
            }
            return@withContext JSONObject(text).getString("id")
        } finally {
            createConn.disconnect()
        }
    }

    suspend fun listFileNamesInFolder(
        token: String,
        folderId: String
    ): Set<String> = withContext(Dispatchers.IO) {
        val names = HashSet<String>()
        var pageToken: String? = null
        do {
            val query = "'$folderId' in parents and trashed=false"
            val urlBuilder = StringBuilder("https://www.googleapis.com/drive/v3/files?q=")
                .append(URLEncoder.encode(query, "UTF-8"))
                .append("&pageSize=1000&fields=nextPageToken,files(name)")
            if (!pageToken.isNullOrBlank()) {
                urlBuilder.append("&pageToken=").append(URLEncoder.encode(pageToken, "UTF-8"))
            }
            val conn = (URL(urlBuilder.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 15000
                readTimeout = 15000
            }
            try {
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.readText().orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException("Could not list folder files ($code): $text")
                }
                val root = JSONObject(text)
                val arr = root.optJSONArray("files")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val name = arr.getJSONObject(i).optString("name", "")
                        if (name.isNotBlank()) names.add(name)
                    }
                }
                pageToken = root.optString("nextPageToken", "").takeIf { it.isNotBlank() }
            } finally {
                conn.disconnect()
            }
        } while (pageToken != null)
        names
    }

    suspend fun downloadTextFile(fileId: String): String = withContext(Dispatchers.IO) {
        val token = getAccessToken()
        val url = "https://www.googleapis.com/drive/v3/files/$fileId?alt=media"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 20000
            readTimeout = 25000
        }
        try {
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Download failed ($code): $text")
            }
            return@withContext text
        } finally {
            conn.disconnect()
        }
    }
}
