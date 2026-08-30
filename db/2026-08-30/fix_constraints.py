import re

with open('info_platform_ddl.sql', 'r', encoding='utf-8') as f:
    content = f.read()

# Replace 'ALTER TABLE ... ADD CONSTRAINT IF NOT EXISTS ...;' with DO block
pattern = r'ALTER TABLE (\w+) ADD CONSTRAINT IF NOT EXISTS (\w+) (PRIMARY KEY\(id\)|UNIQUE \([^)]+\));'

def replacer(m):
    table = m.group(1)
    constraint = m.group(2)
    rest = m.group(3)
    return "DO $$ BEGIN ALTER TABLE %s ADD CONSTRAINT %s %s; EXCEPTION WHEN duplicate_object THEN NULL; END $$;" % (table, constraint, rest)

content = re.sub(pattern, replacer, content)

with open('info_platform_ddl.sql', 'w', encoding='utf-8') as f:
    f.write(content)

print('Done')
