from pathlib import Path
p = Path(r'D:\dev\ddsoft-oa-service\flowengine-oaproject-api\src\test\java\org\flowengine\oaproject\controller\task\OaTaskActionParityContractTest.java')
s = p.read_text(encoding='utf-8')
if 'import org.flowengine.common.tenant.helper.TenantHelper;' not in s:
    s = s.replace('import org.flowengine.common.satoken.utils.LoginHelper;',
                  'import org.flowengine.common.satoken.utils.LoginHelper;\nimport org.flowengine.common.tenant.helper.TenantHelper;')
old = '''        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("77");
            login.when(LoginHelper::getTenantId).thenReturn("000000");
            login.when(LoginHelper::getUsername).thenReturn("tester");'''
new = '''        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("77");
            login.when(LoginHelper::getUsername).thenReturn("tester");
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");'''
assert old in s, 'old block not found'
s = s.replace(old, new)
p.write_text(s, encoding='utf-8')
print('patched')