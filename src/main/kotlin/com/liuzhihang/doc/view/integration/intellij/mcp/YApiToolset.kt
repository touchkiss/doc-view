package com.liuzhihang.doc.view.integration.intellij.mcp

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.intellij.mcpserver.McpToolCallResult
import com.intellij.mcpserver.McpToolset
import com.intellij.mcpserver.annotations.McpDescription
import com.intellij.mcpserver.annotations.McpTool
import com.intellij.mcpserver.annotations.McpToolHintValue
import com.intellij.mcpserver.annotations.McpToolHints
import com.intellij.mcpserver.project
import com.liuzhihang.doc.view.exception.McpException
import com.liuzhihang.doc.view.exception.YApiRemoteException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class YApiToolset : McpToolset {
    override fun displayName() = "Doc View · YApi"

    @McpTool(name = "upload_yapi_api_doc")
    @McpDescription("Generate and upload documentation for a Java controller or method to the selected project's configured YApi. Creates or updates remote documentation.")
    @McpToolHints(readOnlyHint = McpToolHintValue.FALSE)
    suspend fun upload(
        @McpDescription("Fully qualified class name, optionally followed by #methodName.") reference: String
    ): McpToolCallResult = withContext(Dispatchers.IO) {
        val project = currentCoroutineContext().project
        val batch = McpToolHandler().handle(mapOf("projectPath" to project.basePath, "reference" to reference))
        result(Gson().toJson(batch.structuredContent()), batch.isError)
    }

    @McpTool(name = "get_yapi_api_doc", includeProjectPath = false)
    @McpDescription("Read a YApi interface detail link from a technical document, using the matching configured YApi site and project ID.")
    @McpToolHints(readOnlyHint = McpToolHintValue.TRUE)
    suspend fun get(@McpDescription("Full YApi /project/{id}/interface/api/{id} detail URL.") url: String) =
        read { YApiDocumentLookup.get(url) }

    @McpTool(name = "find_yapi_api_docs")
    @McpDescription("Find every documented interface with the exact route in the selected project's YApi. If absent there, search the other configured YApi projects. Returns matching methods and detail links.")
    @McpToolHints(readOnlyHint = McpToolHintValue.TRUE)
    suspend fun find(
        @McpDescription("Business route or absolute business URL. Query and fragment are ignored.") url: String,
        @McpDescription("Optional HTTP method. Omit to match all methods.") method: String? = null
    ): McpToolCallResult {
        val project = currentCoroutineContext().project
        return read { YApiDocumentLookup.find(project, url, method) }
    }

    private suspend fun read(action: () -> JsonObject): McpToolCallResult = withContext(Dispatchers.IO) {
        try {
            val data = action()
            result(data.toString(), data.has("errorCode"))
        } catch (e: McpException) {
            failure(e.code, e.message.orEmpty())
        } catch (e: YApiRemoteException) {
            val code = if (e.kind == YApiRemoteException.Kind.REQUEST_FAILED) McpException.Code.YAPI_REQUEST_FAILED
                       else McpException.Code.YAPI_RESPONSE_INVALID
            failure(code, e.message.orEmpty())
        }
    }

    private fun failure(code: McpException.Code, message: String): McpToolCallResult {
        val data = JsonObject()
        data.addProperty("errorCode", code.name)
        data.addProperty("message", message)
        return result(data.toString(), true)
    }

    private fun result(text: String, error: Boolean = false): McpToolCallResult {
        val data = Json.parseToJsonElement(text).jsonObject
        return if (error) McpToolCallResult.error(text, data) else McpToolCallResult.text(text, data)
    }
}
