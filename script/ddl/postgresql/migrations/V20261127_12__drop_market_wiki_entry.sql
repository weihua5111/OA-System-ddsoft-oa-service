-- 20261127-chenweihua 下线集市旧百科：market_wiki_entry 由 fe_wiki_* 表族取代。
-- 【为什么直接删】旧表是集市模块的单表词条（无空间/目录/版本），对应接口
--   /wiki/entry/* 仅在前端旧百科页调用；前端已整体改接 /wiki/*（flowengine-wiki），
--   保留旧表只会让后来者误以为它是百科的数据源。数据由用户确认可弃。
DROP TABLE IF EXISTS market_wiki_entry;
