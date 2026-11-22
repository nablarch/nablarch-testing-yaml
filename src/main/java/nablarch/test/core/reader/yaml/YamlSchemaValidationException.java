package nablarch.test.core.reader.yaml;

import com.networknt.schema.ValidationMessage;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * YAML 形式のテストデータが、スキーマ（JSON Schema）の検証に失敗したことを表す例外。
 */
public class YamlSchemaValidationException extends IllegalStateException {

    /** 検証に失敗した YAML ファイルのパス */
    private final String filePath;

    /** スキーマ違反の一覧 */
    private final List<ValidationMessage> errors;

    /**
     * コンストラクタ。
     *
     * @param filePath 検証に失敗した YAML ファイルのパス
     * @param errors   スキーマ違反の一覧
     */
    public YamlSchemaValidationException(String filePath, List<ValidationMessage> errors) {
        super("YAML file failed schema validation: " + filePath);
        this.filePath = filePath;
        this.errors = errors;
    }

    /**
     * 検証に失敗した YAML ファイルのパスと、スキーマ違反の一覧を含むメッセージを返す。
     *
     * @return メッセージ
     */
    @Override
    public String getMessage() {
        return "YAML file failed schema validation: " + filePath + "\n"
                + errors.stream().map(ValidationMessage::toString).collect(Collectors.joining("\n"));
    }

    /**
     * スキーマ違反の一覧を返す。
     *
     * @return スキーマ違反の一覧（変更できない）
     */
    public List<ValidationMessage> getErrors() {
        return Collections.unmodifiableList(errors);
    }
}
