-- 20261126-chenweihua 三套旧问答空表清理（0行已核实，设计书§6.2，用户已授权）
DROP TABLE IF EXISTS qs_question, qs_answer, qs_answer_like, qs_answer_like_log,
  qs_question_follow, qs_question_like, qs_question_like_log, qs_question_read,
  qs_question_share, qs_question_user,
  community_question, community_answer, community_question_collect, community_question_like,
  market_question;