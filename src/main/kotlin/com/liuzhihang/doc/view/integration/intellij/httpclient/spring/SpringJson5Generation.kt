@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package com.liuzhihang.doc.view.integration.intellij.httpclient.spring

import com.intellij.httpClient.actions.generation.*
import com.intellij.httpClient.http.request.psi.HttpRequest
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiParameter
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Service(Service.Level.PROJECT)
internal class SpringJson5Generation(private val project: Project, private val scope: CoroutineScope) {
    fun open(source: SmartPsiElementPointer<PsiParameter>, input: LazyHttpRequestUrlsGenerationRequests, fallback: Runnable) {
        scope.launch(Dispatchers.EDT) {
            val requests = withContext(Dispatchers.Default) { readAction { input.requests } }
            if (requests.isEmpty() || !GeneratedJson5Body.enabled(project)) {
                fallback.run()
                return@launch
            }
            val schema = try {
                withContext(Dispatchers.Default) { readAction { source.element?.let(GeneratedJson5Body::schema) } }
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                logger<SpringJson5Generation>().warn("Could not read request body field descriptions", e)
                null
            }
            val native = DefaultHttpRequestGenerationStrategy
            val strategy = object : HttpRequestGenerationStrategy by native {
                override suspend fun processAllRequests(requests: List<HttpRequest>, currentEditor: Editor) {
                    if (schema != null && GeneratedJson5Body.enabled(project)) {
                        WriteCommandAction.runWriteCommandAction(project) {
                            GeneratedJson5Body.annotate(requests, currentEditor, schema)
                        }
                    }
                    native.processAllRequests(requests, currentEditor)
                }
            }
            HttpRequestGenerationManager(project).generateRequestInHttpEditor(requests, strategy)
        }
    }
}
