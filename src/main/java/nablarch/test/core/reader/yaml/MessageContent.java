package nablarch.test.core.reader.yaml;

import nablarch.test.core.file.FixedLengthFile;

import java.util.Map;

/**
 * メッセージ本文（固定長ファイル）と FW 制御ヘッダの組。
 *
 * @author kiyotis
 * @see YamlMessageBuilder#buildMessageContent(Map, String, String, boolean, String)
 */
public final class MessageContent {

    /** FW 制御ヘッダ（FW 制御ヘッダを読まない場合は空の Map） */
    private final Map<String, String> fwHeader;

    /** 本文（固定長ファイル） */
    private final FixedLengthFile body;

    /**
     * コンストラクタ。
     *
     * @param fwHeader FW 制御ヘッダ
     * @param body     本文
     */
    MessageContent(Map<String, String> fwHeader, FixedLengthFile body) {
        this.fwHeader = fwHeader;
        this.body = body;
    }

    /**
     * FW 制御ヘッダを返す。
     *
     * @return FW 制御ヘッダ（FW 制御ヘッダを読まない場合は空の Map）
     */
    public Map<String, String> getFwHeader() {
        return fwHeader;
    }

    /**
     * 本文を返す。
     *
     * @return 本文（固定長ファイル）
     */
    public FixedLengthFile getBody() {
        return body;
    }
}
