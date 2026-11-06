-- 20261106-chenweihua-放宽文件授权对象类型列长度。
-- 领域侧 FileAuth.AUTH_TYPE_USER/ROLE/DEPT 为单词口径，createAuthFromGrant 直接把 authObjType
-- 写入 auth_type，而本列历史为 char(1)（存量 136 行是另一套数字码 '1'），
-- 导致 /fe/file-manager/auth/grant 必然以 "value too long for type character(1)" 失败。
-- 查询侧 FeFileManagerAuthMapper.xml 已按 auth_type / auth_obj_type 双口径匹配，放宽后新旧值均命中。
CREATE TABLE IF NOT EXISTS fe_file_manager_auth_bak_20261106_05 AS SELECT * FROM fe_file_manager_auth;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'fe_file_manager_auth'
                 AND column_name = 'auth_type'
                 AND character_maximum_length = 1) THEN
        ALTER TABLE fe_file_manager_auth ALTER COLUMN auth_type TYPE varchar(20);
    END IF;
END $$;
