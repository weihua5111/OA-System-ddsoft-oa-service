INSERT INTO fe_rsv_scene (id,parent_id,code,name,sort,status,del_flag,create_time)
VALUES (990001,0,'IT_TEST','联调测试场景',99,'1','0',now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_rsv_service (id,scene_id,code,name,slot_model,duration_min,need_accept,need_dispatch,
  need_provider_confirm,need_applicant_confirm,need_service_form,need_start,need_finish,
  need_result_confirm,need_review,dispatch_mode,biz_form,portal_id,pay_amount,refund_rule,
  status,create_time)
VALUES (990002,990001,'IT_TEST_SVC','联调测试会议室预约','fixed_session',30,
  '0','0','0','0','0','0','0','0','0','none','booking',202610070001,10.00,'full',
  'published',now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_rsv_form_def (id,service_id,form_type,form_name,form_content,version,status,del_flag,create_time)
VALUES (990003,990002,'apply','联调申请表',
  '[{"type":"input","field":"company","title":"来访单位"},{"type":"input","field":"reason","title":"来访事由"}]',
  1,'enabled','0',now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_rsv_slot (id,service_id,slot_date,start_time,end_time,session_name,capacity,booked_count,locked_count,waitlist_count,status,version,del_flag,create_time)
VALUES
 (990011,990002,current_date+1,'09:00'::time,'10:00'::time,'上午场',3,0,0,0,'open',0,'0',now()),
 (990012,990002,current_date+1,'10:00'::time,'11:00'::time,'上午二场',1,0,0,0,'open',0,'0',now()),
 (990013,990002,current_date+1,'14:00'::time,'15:00'::time,'下午场',2,0,0,0,'open',0,'0',now())
ON CONFLICT (id) DO NOTHING;
