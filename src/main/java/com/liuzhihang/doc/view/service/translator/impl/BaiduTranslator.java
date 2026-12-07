package com.liuzhihang.doc.view.service.translator.impl;

import java.util.List;
import java.util.Objects;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.annotation.JSONField;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.psi.PsiElement;
import com.liuzhihang.doc.view.utils.HttpUtils;
import org.apache.commons.codec.digest.DigestUtils;
import java.security.SecureRandom;

/**
 * 百度翻译
 *
 * @author wangchao
 * @date 2019/09/01
 */
public class BaiduTranslator extends AbstractTranslator {
    private static final SecureRandom SALT_RANDOM = new SecureRandom();
    private static final Logger LOGGER = Logger.getInstance(BaiduTranslator.class);

    private static final String URL
        = "http://api.fanyi.baidu.com/api/trans/vip/translate?from=auto&to=auto&appid=%s&salt=%s&sign=%s&q=%s";

    @Override
    public String translateEn2Ch(String text, PsiElement psiElement) {
        return get(text);

    }

    @Override
    public String translateCh2En(String text, PsiElement psiElement) {
        return get(text);
    }

    private String get(String text) {
        String json = null;
        String result = "";
        try {
            for (int i = 0; i < 10; i++) {
                StringBuilder saltBuilder = new StringBuilder(16);
                for (int digit = 0; digit < 16; digit++) {
                    saltBuilder.append(SALT_RANDOM.nextInt(10));
                }
                String salt = saltBuilder.toString();
                String sign = DigestUtils.md5Hex(getConfig().getAppId() + text + salt + getConfig().getToken());
                String eText = HttpUtils.encode(text);
                json = HttpUtils.getTranslation(String.format(URL, getConfig().getAppId(), salt, sign, eText),
                    getConfig().getTimeout());
                BaiduResponse response = JSON.parseObject(json, BaiduResponse.class);
                if (response == null || "54003".equals(response.getErrorCode())) {
                    Thread.sleep(500);
                } else {
                    result = Objects.requireNonNull(response).getTransResult().get(0).getDst();
                    break;
                }
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        } catch (Exception _) {
            LOGGER.warn("baidu translate error: please check your key and network");
        }
        return result;
    }

    private static class BaiduResponse {
        @JSONField(name = "error_code")
        private String errorCode;
        @JSONField(name = "error_msg")
        private String errorMsg;
        private String from;
        private String to;
        @JSONField(name = "trans_result")
        private List<TransResult> transResult;

        public void setFrom(String from) {
            this.from = from;
        }

        public String getFrom() {
            return from;
        }

        public void setTo(String to) {
            this.to = to;
        }

        public String getTo() {
            return to;
        }

        public void setTransResult(List<TransResult> transResult) {
            this.transResult = transResult;
        }

        public List<TransResult> getTransResult() {
            return transResult;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public void setErrorCode(String errorCode) {
            this.errorCode = errorCode;
        }

        public String getErrorMsg() {
            return errorMsg;
        }

        public void setErrorMsg(String errorMsg) {
            this.errorMsg = errorMsg;
        }
    }

    private static class TransResult {

        private String src;
        private String dst;

        public void setSrc(String src) {
            this.src = src;
        }

        public String getSrc() {
            return src;
        }

        public void setDst(String dst) {
            this.dst = dst;
        }

        public String getDst() {
            return dst;
        }

    }
}
