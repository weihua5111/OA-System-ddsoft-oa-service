INSERT INTO fe_rsv_bi_panel (id,name,code,layout,refresh_seconds,scope,theme,status,remark,create_time)
VALUES (990021,'预约大屏','booking_screen','[]',30,'ALL','dark','1','联调预置',now())
ON CONFLICT (id) DO NOTHING;
