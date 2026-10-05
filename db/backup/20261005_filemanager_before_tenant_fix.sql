--
-- PostgreSQL database dump
--

\restrict 8t9tgsJK7gE1A1G7uMCm8aKH0ftLC1BHWGVeBgMwR2eyrGO8y1vlunljfNTcY39

-- Dumped from database version 18.6
-- Dumped by pg_dump version 18.6

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Data for Name: fe_file_manager; Type: TABLE DATA; Schema: public; Owner: postgres
--

COPY public.fe_file_manager (id, file_name, file_size, file_type, file_suffix, file_href, file_path, file_parent_id, file_floor, file_parent_path, file_orig_url, version_num, recycle_flag, file_num, library_flag, library_id, is_public, description, tags, create_by, create_time, update_by, update_time, del_flag, tenant_code, is_top, download, browse_count, cover_url, icon, color, library_type, sort_order, status, remark, file_exists, file_exists_check_time, file_md5) FROM stdin;
10	新建文件夹777	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	13	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
6	新建文件夹34534	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	1	\N	\N	\N	0	\N	\N	null	2026-06-03 21:55:44.650745	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	0	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
89	ScreenShot_2026-09-03_144527_186.png	18413	image	png	/im/2026-09/ScreenShot_2026-09-03_144527_186.png	D:\\flowengine\\uploads\\im\\2026-09\\ScreenShot_2026-09-03_144527_186.png	\N	0	\N	\N	1	0	FE17884905377298AF2F3	0	\N	0	\N	\N	1	2026-09-04 10:55:37.734339	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
90	财产查控申请书.docx	15683	word	docx	/filemanager/2026-09/财产查控申请书.docx	D:\\flowengine\\uploads\\filemanager\\2026-09\\财产查控申请书.docx	\N	0	\N	\N	1	0	FE1788930547339425634	0	\N	0	\N	\N	1	2026-09-09 13:09:07.340889	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
61	图标_128x128_128x128_1786827797912.png	11517	image	png	/filemanager/2026-08/图标_128x128_128x128_1786827797912.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\图标_128x128_128x128_1786827797912.png	\N	0	\N	\N	1	0	FE1786827798266325FF4	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
59	image (4).png	1084164	image	png	/filemanager/2026-08/image%20(4).png	D:\\flowengine\\uploads\\filemanager\\2026-08\\image (4).png	\N	0	\N	\N	1	0	FE17868198734633C77BA	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
8	53453	\N	folder	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	null	2026-06-03 22:07:01.481929	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	0	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
7	555555555	\N	folder	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	null	2026-06-03 21:58:04.673254	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	0	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
82	444.xlsx	3245	excel	xlsx	/fe/file/download/20260901/1788262666332_3244.xlsx	/tmp/flowengine/templates/20260901/1788262666332_3244.xlsx	\N	0	\N	\N	1	0	FE1788262666921D10150	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	6	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
9	777	\N	folder	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	null	2026-06-03 22:07:03.464043	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	0	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
96	微信图片_2026-09-08_232354_229.png	60978	image	png	/im/2026-09/微信图片_2026-09-08_232354_229.png	D:\\flowengine\\uploads\\im\\2026-09\\微信图片_2026-09-08_232354_229.png	\N	0	\N	\N	1	0	FE1789092279488B9EA86	0	\N	0	\N	\N	1	2026-09-11 10:04:39.48802	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
103	回归测试文件夹-1018	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-10-05 18:49:48.921105	1	2026-10-05 18:49:48.921105	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	\N	\N	\N
100	ScreenShot_2026-09-04_135854_911.png	110554	image	png	/im/2026-09/ScreenShot_2026-09-04_135854_911.png	D:\\flowengine\\uploads\\im\\2026-09\\ScreenShot_2026-09-04_135854_911.png	\N	0	\N	\N	1	0	FE17891107257744627D6	0	\N	0	\N	\N	1	2026-09-11 15:12:05.774545	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.024948	\N
57	235fffce-eb64-4c18-b70f-d0395ca448ee.png	172166	image	png	/filemanager/2026-08/235fffce-eb64-4c18-b70f-d0395ca448ee.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\235fffce-eb64-4c18-b70f-d0395ca448ee.png	\N	0	\N	\N	1	0	FE17868182669888837E6	0	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
91	新建文件夹3333333333	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-09 15:10:10.299124	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	7	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
92	新建文件夹44444	\N	folder	\N	\N	\N	91	1	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-09 15:10:22.592031	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	7	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
93	新建文件夹5555	\N	folder	\N	\N	\N	92	1	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-09 15:10:29.977226	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	4	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
11	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
12	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
68	test-icon.png	88	image	png	/filemanager/2026-08/test-icon.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\test-icon.png	\N	0	\N	\N	1	0	FE17873658277529EBF72	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
80	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
86	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	6	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
76	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	4	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
84	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	2	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
94	新建文件夹7777	\N	folder	\N	\N	\N	92	1	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-09 15:10:40.969183	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	1	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
88	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:02:08.490435	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
85	测试文件夹abc	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	6	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
87	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	13	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
99	ScreenShot_2026-09-11_150922_454.png	201376	image	png	/im/2026-09/ScreenShot_2026-09-11_150922_454.png	D:\\flowengine\\uploads\\im\\2026-09\\ScreenShot_2026-09-11_150922_454.png	\N	0	\N	\N	1	0	FE178911070946807D698	0	\N	0	\N	\N	1	2026-09-11 15:11:49.469169	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
70	btn_app(1).png	1506	image	png	/filemanager/2026-08/btn_app(1).png	D:\\flowengine\\uploads\\filemanager\\2026-08\\btn_app(1).png	\N	0	\N	\N	1	0	FE1787401361433D63FD7	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
60	image (4).png	1084164	image	png	/filemanager/2026-08/image%20(4).png	D:\\flowengine\\uploads\\filemanager\\2026-08\\image (4).png	\N	0	\N	\N	1	0	FE17868227814959FBA05	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
69	btn_AI.png	1316	image	png	/filemanager/2026-08/btn_AI.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\btn_AI.png	\N	0	\N	\N	1	0	FE1787401355410F51AC3	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
73	icon-128x128-20260828-113309.png	11868	image	png	/filemanager/2026-08/icon-128x128-20260828-113309.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\icon-128x128-20260828-113309.png	\N	0	\N	\N	1	0	FE17881017955330840E1	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
104	【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	92682	word	doc	/filemanager/2026-10/【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	D:\\flowengine\\uploads\\filemanager\\2026-10\\【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	\N	0	\N	\N	1	0	FE17911979828043D05E4	0	\N	0	\N	\N	1	2026-10-05 18:59:42.805564	1	2026-10-05 18:59:42.805564	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	\N	\N	\N
105	【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	92682	word	doc	/filemanager/2026-10/【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	D:\\flowengine\\uploads\\filemanager\\2026-10\\【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	\N	0	\N	\N	1	0	FE17911981081845B0DAF	0	\N	0	\N	\N	1	2026-10-05 19:01:48.18574	1	2026-10-05 19:01:48.18574	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	\N	\N	\N
13	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
14	新建文件夹5	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
79	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	2	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
101	微信图片_2026-09-08_232354_229.png	60978	image	png	/im/2026-09/微信图片_2026-09-08_232354_229.png	D:\\flowengine\\uploads\\im\\2026-09\\微信图片_2026-09-08_232354_229.png	\N	0	\N	\N	1	0	FE1789111258984F03277	0	\N	0	\N	\N	1	2026-09-11 15:20:58.984941	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.024948	\N
106	【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	92682	word	doc	/filemanager/2026-10/【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	D:\\flowengine\\uploads\\filemanager\\2026-10\\【掌动算测】智慧医院数据资产化系统定制化开发项目-141.8万（终稿）.doc	\N	0	\N	\N	1	0	FE1791198401949196679	0	\N	0	\N	\N	1	2026-10-05 19:06:41.949005	1	2026-10-05 19:06:41.949005	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	\N	\N	\N
78	435345.docx	2248	word	docx	/fe/file/download/20260831/1788132509701_7505.docx	/tmp/flowengine/templates/20260831/1788132509701_7505.docx	\N	0	\N	\N	1	0	FE178813250971749C314	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
15	新建文件夹5	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
16	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
17	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
18	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
19	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
83	MSI_MEG_ACE.jpg	4450521	image	jpg	/filemanager/2026-09/MSI_MEG_ACE.jpg	D:\\flowengine\\uploads\\filemanager\\2026-09\\MSI_MEG_ACE.jpg	\N	0	\N	\N	1	0	FE17882626729070B14A1	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
58	微信图片_20260113201139_94_5667.png	232876	image	png	/filemanager/2026-08/微信图片_20260113201139_94_5667.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\微信图片_20260113201139_94_5667.png	\N	0	\N	\N	1	0	FE17868197396651ED8C7	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	4	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
97	ScreenShot_2026-09-04_002824_168.png	18106	image	png	/im/2026-09/ScreenShot_2026-09-04_002824_168.png	D:\\flowengine\\uploads\\im\\2026-09\\ScreenShot_2026-09-04_002824_168.png	\N	0	\N	\N	1	0	FE1789092288501E65B64	0	\N	0	\N	\N	1	2026-09-11 10:04:48.501345	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
98	新建 文本文档.txt	2799	text	txt	/im/2026-09/新建%20文本文档.txt	D:\\flowengine\\uploads\\im\\2026-09\\新建 文本文档.txt	\N	0	\N	\N	1	0	FE1789092300233286913	0	\N	0	\N	\N	1	2026-09-11 10:05:00.233525	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
20	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022309	\N
75	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	1	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	2	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
24	91072131720886a1abd08212429745ae.webp	12454	image	webp	/91072131720886a1abd08212429745ae.webp	C:\\\\Users\\\\Administrator\\\\AppData\\\\Local\\\\JetBrains\\\\IntelliJIdea2026.1\\\\compile-server/flowengine/uploads/91072131720886a1abd08212429745ae.webp	\N	0	\N	\N	1	0	FE17815302273041D38BD	0	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022309	\N
62	图标_128x128_128x128_1786827815236.png	11517	image	png	/filemanager/2026-08/图标_128x128_128x128_1786827815236.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\图标_128x128_128x128_1786827815236.png	\N	0	\N	\N	1	0	FE17868278155635C15D5	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
63	图标_128x128_128x128_1786829758666.png	11517	image	png	/filemanager/2026-08/图标_128x128_128x128_1786829758666.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\图标_128x128_128x128_1786829758666.png	\N	0	\N	\N	1	0	FE1786829758678930FC2	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
64	图标_128x128_128x128_1786829763572.png	11517	image	png	/filemanager/2026-08/图标_128x128_128x128_1786829763572.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\图标_128x128_128x128_1786829763572.png	\N	0	\N	\N	1	0	FE17868297638999B19FF	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
65	图标_128x12834_128x128_1786840174166.png	12086	image	png	/filemanager/2026-08/图标_128x12834_128x128_1786840174166.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\图标_128x12834_128x128_1786840174166.png	\N	0	\N	\N	1	0	FE17868401741827A50A0	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
25	wechat_2025-12-19_135858_876.png	177831	image	png	/wechat_2025-12-19_135858_876.png	C:\\\\Users\\\\Administrator\\\\AppData\\\\Local\\\\JetBrains\\\\IntelliJIdea2026.1\\\\compile-server/flowengine/uploads/wechat_2025-12-19_135858_876.png	\N	0	\N	\N	1	0	FE178153023152257FCE8	0	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022309	\N
72	icon-128x128-20260828-113357.png	11868	image	png	/filemanager/2026-08/icon-128x128-20260828-113357.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\icon-128x128-20260828-113357.png	\N	0	\N	\N	1	0	FE178788804316324AFB1	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	2	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
102	ScreenShot_2026-09-13_204506_105.png	567127	image	png	/common/2026-09/ScreenShot_2026-09-13_204506_105.png	D:\\flowengine\\uploads\\common\\2026-09\\ScreenShot_2026-09-13_204506_105.png	\N	0	\N	\N	1	0	FE1789401535795BDD4F9	0	\N	0	\N	\N	1	2026-09-14 23:58:55.796635	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.024948	\N
21	91072131720886a1abd08212429745ae.webp	12454	image	webp	/admin/file_manager/download?path=20260615/f63af182-5564-4792-ace2-07ee26b111ce.webp	/tmp/flowengine/file/20260615/f63af182-5564-4792-ace2-07ee26b111ce.webp	\N	0	\N	\N	1	0	FE178152885309434595D	0	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022309	\N
22	wechat_2025-11-27_235709_259.png	42875	image	png	/admin/file_manager/download?path=20260615/95b0325d-d238-476d-ae99-7ced072408ad.png	/tmp/flowengine/file/20260615/95b0325d-d238-476d-ae99-7ced072408ad.png	\N	0	\N	\N	1	0	FE1781528863515C58BE9	0	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022309	\N
56	微信图片_20260113201139_94_5667.png	232876	image	png	/filemanager/2026-08/微信图片_20260113201139_94_5667.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\微信图片_20260113201139_94_5667.png	\N	0	\N	\N	1	0	FE1786816014955EA1F2C	0	\N	0	\N	\N	null	2026-09-02 11:42:00.865278	null	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
95	新建文件夹	\N	folder	\N	\N	\N	93	1	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-09 20:13:27.146706	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.023948	\N
81	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	2	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
74	新建文件夹	\N	folder	\N	\N	\N	\N	0	\N	\N	\N	0	\N	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	2	\N	\N	\N	\N	0	1	\N	1	2026-10-05 01:00:00.022945	\N
66	btn_AI.png	1316	image	png	/filemanager/2026-08/btn_AI.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\btn_AI.png	\N	0	\N	\N	1	0	FE17868908356758684AB	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
67	btn_AI(1).png	1316	image	png	/filemanager/2026-08/btn_AI(1).png	D:\\flowengine\\uploads\\filemanager\\2026-08\\btn_AI(1).png	\N	0	\N	\N	1	0	FE1786890839569F064E9	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
77	435345.docx	2248	word	docx	/fe/file/download/20260831/1788132508496_9225.docx	/tmp/flowengine/templates/20260831/1788132508496_9225.docx	\N	0	\N	\N	1	1	FE1788132509278B00686	\N	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
71	icon-128x128-20260828-113309.png	11868	image	png	/filemanager/2026-08/icon-128x128-20260828-113309.png	D:\\flowengine\\uploads\\filemanager\\2026-08\\icon-128x128-20260828-113309.png	\N	0	\N	\N	1	0	FE1787888026797AFC021	0	\N	0	\N	\N	1	2026-09-02 11:42:00.865278	1	2026-10-05 01:00:00.030845	0	\N	\N	\N	\N	\N	\N	\N	\N	0	1	\N	0	2026-10-05 01:00:00.022945	\N
\.


--
-- Data for Name: fe_file_manager_auth; Type: TABLE DATA; Schema: public; Owner: postgres
--

COPY public.fe_file_manager_auth (id, file_id, auth_type, auth_obj_id, auth_obj_name, auth_obj_type, read_auth, down_auth, edit_auth, del_auth, create_auth, owner_auth, tenant_code, create_time, update_time, logger_auth, inherit_flag, create_by, update_by) FROM stdin;
1	4	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 21:52:59.983557	\N	0	0	\N	\N
2	5	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 21:53:07.174635	\N	0	0	\N	\N
3	6	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 21:55:44.651742	\N	0	0	\N	\N
4	7	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 21:58:04.673254	\N	0	0	\N	\N
5	8	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 22:07:01.487909	\N	0	0	\N	\N
6	9	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 22:07:03.465073	\N	0	0	\N	\N
7	10	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-03 22:36:43.598872	\N	0	0	\N	\N
8	11	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 15:52:49.427511	\N	0	0	\N	\N
9	12	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 15:52:54.697146	\N	0	0	\N	\N
10	13	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 15:53:01.852987	\N	0	0	\N	\N
11	14	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 16:06:07.774103	\N	0	0	\N	\N
12	15	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 16:07:06.385082	\N	0	0	\N	\N
13	16	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 16:08:58.067098	\N	0	0	\N	\N
14	17	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 16:09:18.805081	\N	0	0	\N	\N
15	18	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 16:17:19.211668	\N	0	0	\N	\N
16	19	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-04 16:17:24.314767	\N	0	0	\N	\N
17	20	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-05 00:20:16.390727	\N	0	0	\N	\N
18	21	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-15 21:07:33.104271	\N	0	0	\N	\N
19	22	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-15 21:07:43.516909	\N	0	0	\N	\N
20	23	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-15 21:17:36.305297	\N	0	0	\N	\N
21	24	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-15 21:30:27.309062	\N	0	0	\N	\N
22	25	1	null	\N	user	1	1	1	1	1	1	\N	2026-06-15 21:30:31.523156	\N	0	0	\N	\N
23	26	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-12 20:56:23.172769	\N	0	0	\N	\N
24	27	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-12 20:56:57.441373	\N	0	0	\N	\N
25	28	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 09:23:39.472654	\N	0	0	\N	\N
26	29	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 09:42:23.132311	\N	0	0	\N	\N
27	30	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 09:53:35.23009	\N	0	0	\N	\N
28	31	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:16:56.226015	\N	0	0	\N	\N
29	32	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:17:01.398743	\N	0	0	\N	\N
30	33	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:17:05.563422	\N	0	0	\N	\N
31	34	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:24:04.959034	\N	0	0	\N	\N
32	35	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:24:19.42638	\N	0	0	\N	\N
33	36	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:25:57.948062	\N	0	0	\N	\N
34	37	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:26:07.247532	\N	0	0	\N	\N
35	38	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:26:21.911941	\N	0	0	\N	\N
36	39	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:41:46.238778	\N	0	0	\N	\N
37	40	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:45:10.772211	\N	0	0	\N	\N
38	41	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:56:12.213774	\N	0	0	\N	\N
39	42	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:56:18.417557	\N	0	0	\N	\N
40	43	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-13 10:56:25.021356	\N	0	0	\N	\N
41	44	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 11:52:23.012607	\N	0	0	\N	\N
42	45	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 18:55:17.167536	\N	0	0	\N	\N
43	46	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 22:37:28.002039	\N	0	0	\N	\N
44	47	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 22:41:16.418755	\N	0	0	\N	\N
45	48	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 22:54:15.153594	\N	0	0	\N	\N
46	49	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 22:54:54.201148	\N	0	0	\N	\N
47	50	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 23:05:19.01026	\N	0	0	\N	\N
48	51	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 23:19:43.817277	\N	0	0	\N	\N
49	52	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 23:22:11.552326	\N	0	0	\N	\N
50	53	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 23:22:50.900546	\N	0	0	\N	\N
51	54	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 23:25:50.593715	\N	0	0	\N	\N
52	55	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-15 23:26:13.762981	\N	0	0	\N	\N
53	56	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-16 01:46:54.961634	\N	0	0	\N	\N
54	57	1	null	\N	user	1	1	1	1	1	1	\N	2026-08-16 02:24:26.99286	\N	0	0	\N	\N
55	58	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 02:48:59.669883	\N	0	0	\N	\N
56	59	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 02:51:13.464337	\N	0	0	\N	\N
57	60	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 03:39:41.500908	\N	0	0	\N	\N
58	61	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 05:03:18.27194	\N	0	0	\N	\N
59	62	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 05:03:35.564517	\N	0	0	\N	\N
60	63	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 05:35:58.680598	\N	0	0	\N	\N
61	64	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 05:36:03.900103	\N	0	0	\N	\N
62	65	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 08:29:34.184369	\N	0	0	\N	\N
63	66	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 22:33:55.680501	\N	0	0	\N	\N
64	67	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-16 22:33:59.569883	\N	0	0	\N	\N
65	68	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-22 10:30:27.766717	\N	0	0	\N	\N
66	69	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-22 20:22:35.412877	\N	0	0	\N	\N
67	70	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-22 20:22:41.43479	\N	0	0	\N	\N
68	71	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-28 11:33:46.812907	\N	0	0	\N	\N
69	72	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-28 11:34:03.164802	\N	0	0	\N	\N
70	73	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-30 22:56:35.541118	\N	0	0	\N	\N
71	74	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 07:24:51.507994	\N	0	0	\N	\N
72	75	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 07:24:56.954237	\N	0	0	\N	\N
73	76	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 07:25:02.370922	\N	0	0	\N	\N
74	77	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 07:28:29.282006	\N	0	0	\N	\N
75	78	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 07:28:29.717006	\N	0	0	\N	\N
76	79	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 10:56:11.009017	\N	0	0	\N	\N
77	80	1	1	\N	user	1	1	1	1	1	1	\N	2026-08-31 10:56:14.85665	\N	0	0	\N	\N
78	81	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-01 19:37:39.985111	\N	0	0	\N	\N
79	82	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-01 19:37:46.924106	\N	0	0	\N	\N
80	83	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-01 19:37:52.908835	\N	0	0	\N	\N
81	84	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-01 20:49:49.497915	\N	0	0	\N	\N
82	85	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-01 20:50:38.853024	\N	0	0	\N	\N
83	86	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-02 00:23:28.642868	\N	0	0	\N	\N
84	87	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-02 00:23:34.737407	\N	0	0	\N	\N
85	88	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-02 11:02:08.493437	\N	0	0	\N	\N
86	89	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-04 10:55:37.754038	\N	0	0	\N	\N
87	90	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-09 13:09:07.34489	\N	0	0	\N	\N
88	91	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-09 15:10:10.333393	\N	0	0	\N	\N
89	92	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-09 15:10:22.59303	\N	0	0	\N	\N
90	93	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-09 15:10:29.977226	\N	0	0	\N	\N
91	94	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-09 15:10:40.9707	\N	0	0	\N	\N
92	95	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-09 20:13:27.151662	\N	0	0	\N	\N
93	96	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-11 10:04:39.503189	\N	\N	\N	\N	\N
94	97	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-11 10:04:48.502404	\N	\N	\N	\N	\N
95	98	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-11 10:05:00.236201	\N	\N	\N	\N	\N
96	99	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-11 15:11:49.482169	\N	\N	\N	\N	\N
97	100	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-11 15:12:05.775546	\N	\N	\N	\N	\N
98	101	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-11 15:20:58.988337	\N	\N	\N	\N	\N
99	102	1	1	\N	user	1	1	1	1	1	1	\N	2026-09-14 23:58:55.837686	\N	\N	\N	\N	\N
100	103	1	1	admin	user	1	1	1	1	1	1	\N	2026-10-05 18:49:48.92998	\N	\N	\N	\N	\N
101	104	1	1	admin	user	1	1	1	1	1	1	\N	2026-10-05 18:59:42.807564	\N	\N	\N	\N	\N
102	105	1	1	admin	user	1	1	1	1	1	1	\N	2026-10-05 19:01:48.186694	\N	\N	\N	\N	\N
103	106	1	1	admin	user	1	1	1	1	1	1	\N	2026-10-05 19:06:41.955026	\N	\N	\N	\N	\N
\.


--
-- Data for Name: fe_file_manager_recycle; Type: TABLE DATA; Schema: public; Owner: postgres
--

COPY public.fe_file_manager_recycle (id, file_id, file_name, file_size, file_type, file_href, file_floor, file_path, recycle_time, expire_time, delete_by, tenant_code) FROM stdin;
1	75	新建文件夹	\N	folder	\N	0	\N	2026-09-10 01:15:32.987517	\N	1	\N
2	77	435345.docx	2248	word	/fe/file/download/20260831/1788132508496_9225.docx	0	/tmp/flowengine/templates/20260831/1788132508496_9225.docx	2026-09-10 01:15:35.711253	\N	1	\N
\.


--
-- Data for Name: fe_file_manager_share; Type: TABLE DATA; Schema: public; Owner: postgres
--

COPY public.fe_file_manager_share (id, share_code, file_id, file_ids, share_type, share_range, password, effective_time, expire_time, btn_down, btn_edit, btn_saveas, view_count, create_by, create_time, del_flag, tenant_code) FROM stdin;
1	96f411bb8663	104	\N	1	1	$2a$10$atVISyCuLzAs0Wq.4cZ9SeFehaVvQAxm7DZFvj1ZY9Lqz0HyGy4dC	\N	\N	1	0	0	0	1	2026-10-05 19:08:58.841244	0	
\.


--
-- Name: fe_file_manager_auth_id_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--

SELECT pg_catalog.setval('public.fe_file_manager_auth_id_seq', 103, true);


--
-- Name: fe_file_manager_id_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--

SELECT pg_catalog.setval('public.fe_file_manager_id_seq', 106, true);


--
-- Name: fe_file_manager_recycle_id_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--

SELECT pg_catalog.setval('public.fe_file_manager_recycle_id_seq', 2, true);


--
-- Name: fe_file_manager_share_id_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--

SELECT pg_catalog.setval('public.fe_file_manager_share_id_seq', 1, true);


--
-- PostgreSQL database dump complete
--

\unrestrict 8t9tgsJK7gE1A1G7uMCm8aKH0ftLC1BHWGVeBgMwR2eyrGO8y1vlunljfNTcY39

