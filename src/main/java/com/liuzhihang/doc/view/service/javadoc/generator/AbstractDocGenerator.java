package com.liuzhihang.doc.view.service.javadoc.generator;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.service.generator.DeferredDocGenerator;

/**
 * 抽象文档生成器
 *
 * @author wangchao
 * @date 2024/03/11
 */
public abstract class AbstractDocGenerator implements DeferredDocGenerator {

    /**
     * 获取配置
     *
     * @return {@code EasyDocConfig }
     */
    protected abstract EasyDocConfig getConfig();
}
