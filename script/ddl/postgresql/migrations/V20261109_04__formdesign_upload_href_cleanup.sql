-- 20261109-chenweihua-统一附件上传后，库里残留的 /api、/dev-api 代理前缀走不到静态资源映射，图片必然 404
-- 只处理以旧代理前缀开头的相对路径；http(s) 外链、已是 /模块/年-月/ 的 fileHref 一律不动
-- 幂等：WHERE 只圈定仍带旧前缀的行，重跑第二次 0 行；备份表名带日期序号，重跑不覆盖首次备份

CREATE TABLE IF NOT EXISTS form_design_bak_20261109_04 AS SELECT * FROM form_design;
CREATE TABLE IF NOT EXISTS fe_form_market_bak_20261109_04 AS SELECT * FROM fe_form_market;
CREATE TABLE IF NOT EXISTS fe_wf_model_bak_20261109_04 AS SELECT * FROM fe_wf_model;
CREATE TABLE IF NOT EXISTS studio_project_bak_20261109_04 AS SELECT * FROM studio_project;

UPDATE form_design
SET cover = regexp_replace(cover, '^/(dev-)?api/', '/'),
    preview = regexp_replace(preview, '(^|,)/(dev-)?api/', '\1/', 'g')
WHERE cover ~ '^/(dev-)?api/' OR preview ~ '(^|,)/(dev-)?api/';

UPDATE fe_form_market
SET cover_image = regexp_replace(cover_image, '^/(dev-)?api/', '/'),
    preview = regexp_replace(preview, '(^|,)/(dev-)?api/', '\1/', 'g')
WHERE cover_image ~ '^/(dev-)?api/' OR preview ~ '(^|,)/(dev-)?api/';

UPDATE fe_wf_model
SET cover = regexp_replace(cover, '^/(dev-)?api/', '/'),
    preview = regexp_replace(preview, '(^|,)/(dev-)?api/', '\1/', 'g')
WHERE cover ~ '^/(dev-)?api/' OR preview ~ '(^|,)/(dev-)?api/';

UPDATE studio_project
SET cover_url = regexp_replace(cover_url, '^/(dev-)?api/', '/')
WHERE cover_url ~ '^/(dev-)?api/';

-- 清洗后必须没有任何旧前缀残留，否则说明正则漏了形态，中断事务等人工核对
DO $$
DECLARE
  remaining integer;
BEGIN
  SELECT count(*) INTO remaining
  FROM (
    SELECT cover AS val FROM form_design
    UNION ALL SELECT preview FROM form_design
    UNION ALL SELECT cover_image FROM fe_form_market
    UNION ALL SELECT preview FROM fe_form_market
    UNION ALL SELECT cover FROM fe_wf_model
    UNION ALL SELECT preview FROM fe_wf_model
    UNION ALL SELECT cover_url FROM studio_project
  ) v
  WHERE val ~ '(^|,)/(dev-)?api/';

  IF remaining > 0 THEN
    RAISE EXCEPTION '清洗后仍有 % 行带旧代理前缀，终止迁移', remaining;
  END IF;
END $$;
