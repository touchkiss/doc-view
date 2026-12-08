package com.liuzhihang.doc.view.service.impl;

import com.intellij.openapi.progress.ProgressManager;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiParameter;
import com.intellij.psi.PsiType;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import com.liuzhihang.doc.view.enums.FrameworkEnum;
import com.liuzhihang.doc.view.service.DtoSchemaCacheService;
import com.liuzhihang.doc.view.service.DocViewService;
import com.liuzhihang.doc.view.utils.DocViewUtils;
import com.liuzhihang.doc.view.utils.CustomPsiCommentUtils;
import com.liuzhihang.doc.view.utils.ParamPsiUtils;
import com.liuzhihang.doc.view.service.spring.SpringEndpoints;
import com.liuzhihang.doc.view.utils.SpringPsiUtils;
import com.liuzhihang.doc.view.utils.UrlRewriteUtils;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Supplier;

import static com.intellij.java.syntax.parser.JavaKeywords.VOID;

/**
 * @author liuzhihang
 * @date 2020/3/3 13:32
 */
public class SpringDocViewServiceImpl implements DocViewService {

    @Override
    public boolean checkMethod(@NotNull PsiMethod targetMethod) {
        return SpringEndpoints.isHandler(targetMethod);
    }

    @NotNull
    @Override
    public List<CodeDocument> buildClassDoc(@NotNull PsiClass psiClass) {

        List<CodeDocument> docViewList = new LinkedList<>();

        for (PsiMethod method : psiClass.getMethods()) {
            ProgressManager.checkCanceled();

            if (!SpringEndpoints.isHandler(method)) {
                continue;
            }

            CodeDocument docView = buildClassMethodDoc(psiClass, method);
            docViewList.add(docView);
        }

        return docViewList;
    }

    @NotNull
    @Override
    public CodeDocument buildClassMethodDoc(PsiClass psiClass, @NotNull PsiMethod psiMethod) {
        ProgressManager.checkCanceled();

        CodeDocument docView = new CodeDocument();
        docView.setPsiClass(psiClass);
        docView.setPsiMethod(psiMethod);
        docView.setDocTitle(DocViewUtils.getTitle(psiClass));
        docView.setName(DocViewUtils.getName(psiMethod));
        docView.setDescription(DocViewUtils.methodDescription(psiMethod));
        docView.setSince(CustomPsiCommentUtils.tagDocComment(psiMethod.getDocComment(), "since"));
        docView.setVersion(CustomPsiCommentUtils.tagDocComment(psiMethod.getDocComment(), "version"));
        docView.setPath(UrlRewriteUtils.rewrite(psiClass.getProject(), SpringEndpoints.path(psiClass, psiMethod)));
        docView.setMethod(SpringEndpoints.httpMethod(psiMethod));
        docView.setDomain(Collections.emptyList());
        docView.setType(FrameworkEnum.SPRING);

        PsiParameter requestBody = SpringPsiUtils.requestBodyParam(psiMethod);
        ContentTypeEnum contentType = SpringPsiUtils.contentType(psiMethod);
        docView.setContentType(contentType);
        if (contentType == ContentTypeEnum.MULTIPART) {
            docView.setMultipartParts(SpringPsiUtils.buildMultipartParts(psiMethod));
        }
        if (psiMethod.hasParameters()) {
            docView.setReqParamList(SpringPsiUtils.buildFormParam(psiMethod));
            docView.setReqFormExample(SpringPsiUtils.reqParamKV(docView.getReqParamList()));
        }
        if (requestBody != null) {
            docView.setReqBody(cachedBody(psiClass, requestCacheRole(psiClass, psiMethod, requestBody), requestBody.getType(),
                    () -> SpringPsiUtils.buildBody(requestBody)));
            docView.setReqBodyExample(SpringPsiUtils.reqBodyJson(requestBody));
        }
        docView.setHeaderList(SpringPsiUtils.buildHeader(psiMethod, contentType));

        PsiType returnType = psiMethod.getReturnType();
        if (returnType != null && returnType.isValid() && !returnType.equalsToText(VOID)) {
            docView.setRespBody(cachedBody(psiClass, "spring-response-body", returnType,
                    () -> ParamPsiUtils.buildRespBody(returnType)));
            docView.setRespExample(ParamPsiUtils.getRespBodyJson(returnType));
        }
        return docView;
    }

    /** Scalar request bodies contain parameter metadata, so their identity cannot be just the type. */
    private static String requestCacheRole(PsiClass psiClass, PsiMethod method, PsiParameter parameter) {
        var file = psiClass.getContainingFile();
        var virtualFile = file == null ? null : file.getVirtualFile();
        String source = virtualFile == null
                ? String.valueOf(psiClass.getQualifiedName()) + ":memory:" + System.identityHashCode(method)
                : virtualFile.getUrl();
        return "spring-request-body:" + source + ":" + method.getTextOffset() + ":" + parameter.getName();
    }

    private SchemaNode cachedBody(@NotNull PsiClass psiClass, @NotNull String role, @NotNull PsiType type,
                            @NotNull Supplier<SchemaNode> bodySupplier) {
        DtoSchemaCacheService cacheService = DtoSchemaCacheService.getInstance(psiClass.getProject());
        DtoSchemaCacheService.DtoSchemaCacheKey key = cacheService.key(role, type.getCanonicalText());
        SchemaNode cachedBody = cacheService.getBody(key);
        if (cachedBody != null) {
            return cachedBody;
        }
        SchemaNode body = bodySupplier.get();
        cacheService.putBody(key, body);
        return body;
    }

}
