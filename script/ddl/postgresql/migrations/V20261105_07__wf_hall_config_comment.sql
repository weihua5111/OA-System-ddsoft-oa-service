-- ============================================================================
-- 20261105 流程使用帮助配置：同步列注释（无结构变更、无数据变更）
--
-- 前端「使用帮助配置」页新增两项能力：
--   1. 基本信息富文本支持文字大小 / 文字颜色，编辑器输出
--      <span style="font-size: …; color: …">；
--   2. 底部操作按钮增加显示开关，随 footer_buttons 以 enabled 键透传
--      （一并补齐上一版已上线、但列注释未同步的 helpEnabled 键）。
--
-- 为什么不改表结构、不改 Java 逻辑：
--   basic_info 是 text，无长度上限，内联样式只是字符串内容；
--   footer_buttons 是 jsonb，DTO / 领域模型均为 Map<String,Object> 整份透传，加键自动保留；
--   保存接口 /workflow/definition/hall/config 已在 xss.excludeUrls 豁免，
--   富文本标签与 style 属性不会被 HtmlUtil.cleanHtmlTag 剥掉；
--   读取侧预览页经 sanitizeRichTextHtml（DOMPurify 白名单，保留 style）后再 v-html。
--
-- 本脚本只更新字典注释，让库内说明与前端契约一致；不执行也不影响功能。
-- 不改 V20261104_06__wf_hall_config.sql：那份已执行，改内容会触发 Flyway checksum 校验失败。
-- ============================================================================

COMMENT ON COLUMN public.fe_wf_hall_config.basic_info IS
    '基本情况富文本 HTML；允许 Tiptap 输出的 <span style="font-size: …; color: …"> 等内联排版';

COMMENT ON COLUMN public.fe_wf_hall_config.footer_buttons IS
    '底部按钮配置 JSONB：{fav,share,consult,viewGuide,apply} 每项含 label；enabled 控制底部按钮是否显示，helpEnabled 控制是否启用使用帮助引导';
