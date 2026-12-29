# -*- coding: utf-8 -*-
import io
import json

p = r"D:\dev\ddsoft-oa-service\spec\schema\action\workflow.initiated.list.output.json"
d = json.load(io.open(p, encoding="utf-8"))
props = d["properties"]
props["count"]["description"] = "我发起的流程业务总数（SQL count(*)，不受 limit 截断）；旧实现为该页条数"
new = {}
for k, v in props.items():
    new[k] = v
    if k == "count":
        new["returned"] = {
            "type": "integer",
            "minimum": 0,
            "description": "本次返回条数（= items 长度，受 limit 截断）；count > returned 表示还有更多",
        }
d["properties"] = new
io.open(p, "w", encoding="utf-8", newline="\n").write(json.dumps(d, ensure_ascii=False, indent=2) + "\n")
print("ok", list(d["properties"].keys()))