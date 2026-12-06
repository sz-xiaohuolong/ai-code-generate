package com.xhl.aicodegenerate.constant;

public interface AppConstant {

    /** 应用创建和代码生成共用的需求长度上限。 */
    int MAX_GENERATION_PROMPT_LENGTH = 20_000;

    /**
     * 精选应用的优先级
     */
    Integer GOOD_APP_PRIORITY = 99;

    /**
     * 默认应用优先级
     */
    Integer DEFAULT_APP_PRIORITY = 0;


    /**
     * 应用生成目录
     */
    String CODE_OUTPUT_ROOT_DIR = System.getProperty("user.dir") + "/tmp/code_output";

    /**
     * 应用部署目录
     */
    String CODE_DEPLOY_ROOT_DIR = System.getProperty("user.dir") + "/tmp/code_deploy";

    /**
     * 应用部署域名
     */
    String CODE_DEPLOY_HOST = System.getProperty(
            "app.deploy.host",
            System.getenv().getOrDefault("APP_DEPLOY_HOST", "http://localhost")
    );

    /**
     * 应用封面目录
     */
    String COVER_OUTPUT_ROOT_DIR = System.getProperty("user.dir") + "/tmp/cover";

}
