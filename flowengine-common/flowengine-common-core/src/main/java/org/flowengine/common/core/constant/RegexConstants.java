package org.flowengine.common.core.constant;

/**
 * 通用正则表达式常量
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class RegexConstants {
    /** Mobile phone regex */
    public static final String MOBILE = "^1[3-9]\\d{9}$";
    /** Password regex (8-20 chars, must contain letters and numbers) */
    public static final String PASSWORD = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d]{8,20}$";
    /** Permission string regex */
    public static final String PERMISSION_STRING = "^:[a-zA-Z0-9]+$";
    /** Dictionary type regex */
    public static final String DICTIONARY_TYPE = "^[a-z][a-z0-9_]*$";
    /** ID card last 6 digits */
    public static final String ID_CARD_LAST_6 = "^\\d{6}$";
    /** QQ number */
    public static final String QQ_NUMBER = "^[1-9]\\d{5,10}$";
    /** Postal code */
    public static final String POSTAL_CODE = "^\\d{6}$";
    /** Account */
    public static final String ACCOUNT = "^[a-zA-Z][a-zA-Z0-9_]{4,15}$";
    /** Status */
    public static final String STATUS = "^[01]$";
}
