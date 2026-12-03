package nablarch.test.core.reader.yaml;

import nablarch.test.core.db.DbInfo;
import nablarch.test.core.db.DefaultValues;
import nablarch.test.core.db.TableData;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static nablarch.test.core.reader.yaml.YamlSection.FIELD_GROUP_ID;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_ID;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_ROWS;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_TABLE;
import static nablarch.test.core.reader.yaml.YamlSection.KEY_LIST_MAPS;
import static nablarch.test.core.reader.yaml.YamlSection.castMap;
import static nablarch.test.core.reader.yaml.YamlSection.dropBlankRows;
import static nablarch.test.core.reader.yaml.YamlSection.getList;
import static nablarch.test.core.reader.yaml.YamlSection.groupMatches;
import static nablarch.test.core.reader.yaml.YamlSection.interpret;
import static nablarch.test.core.reader.yaml.YamlSection.isMarker;
import static nablarch.test.core.reader.yaml.YamlSection.objectToString;
import static nablarch.test.core.reader.yaml.YamlSection.resolveColumns;
import static nablarch.test.core.reader.yaml.YamlSection.toStr;

/**
 * YAML のテーブル系セクション（{@code setup_tables}／{@code expected_tables}／
 * {@code expected_complete_tables}／{@code list_maps}）から、本体のオブジェクト（{@link TableData} および
 * list_maps 行リスト）を直接組み立てるビルダ。
 *
 * @author kiyotis
 */
public final class YamlTableDataBuilder {

    /** データベース情報 */
    private final DbInfo dbInfo;

    /** データベースのデフォルト値 */
    private final DefaultValues defaultValues;

    /** 取得元パスごとにインタープリタを決めるもの */
    private final InterpreterResolver interpreterResolver;

    /**
     * コンストラクタ。
     *
     * @param dbInfo              DB 情報（テーブル構築に使用）
     * @param defaultValues       デフォルト値設定（{@code fillDefaultValues} に使用）
     * @param interpreterResolver 取得元パスごとにインタープリタを決めるもの
     */
    public YamlTableDataBuilder(DbInfo dbInfo, DefaultValues defaultValues,
                                InterpreterResolver interpreterResolver) {
        this.dbInfo = dbInfo;
        this.defaultValues = defaultValues;
        this.interpreterResolver = interpreterResolver;
    }

    /**
     * テーブル系セクションから指定グループの {@link TableData} 群を組み立てる。
     *
     * @param yaml         YAML トップレベル Map
     * @param sectionKey   セクションキー（例: {@code "setup_tables"}）
     * @param groupId      整形済みグループ ID（例: {@code "[case01]"} または {@code ""}）
     * @param fillDefaults true の場合 {@link TableData#fillDefaultValues()} を適用する
     * @param basePath     取得元パス
     * @return TableData リスト
     * @throws IllegalStateException エントリに {@code table} が無い場合、
     *                               値がバックスラッシュと {@code r} の 2 文字を含む場合
     */
    public List<TableData> buildTableDataList(Map<String, Object> yaml, String sectionKey, String groupId,
                                              boolean fillDefaults, String basePath) {
        List<TableData> result = new ArrayList<TableData>();
        List<TestDataInterpreter> interps = interpreterResolver.resolve(basePath);
        for (Object entry : getList(yaml, sectionKey)) {
            Map<String, Object> map = castMap(entry);
            if (!groupMatches(toStr(map.get(FIELD_GROUP_ID)), groupId)) {
                continue;
            }
            String tableName = toStr(map.get(FIELD_TABLE));
            if (tableName == null) {
                throw new IllegalStateException(
                        "Missing required field 'table' in " + sectionKey + " entry. groupId=" + groupId
                                + ", basePath=" + basePath);
            }
            // インタープリタに通す前に、行として存在しないものを取り除く（本体と同じ順序）
            List<Object> rows = dropBlankRows(getList(map, FIELD_ROWS));
            List<String> columnNames = resolveColumns(rows);
            List<List<String>> rawRows = extractRows(rows, columnNames);
            // rows が空（rows: []）のテーブルも、本体と同じく 0 行の TableData として返す
            // （setup_tables では、テーブルを空にする指示になる）
            result.add(buildTableData(tableName, columnNames, rawRows, fillDefaults, interps,
                    YamlSection.entrySource(sectionKey, FIELD_TABLE, tableName)));
        }
        return result;
    }

    /**
     * 1 エントリ分の {@link TableData} を組み立てる。
     *
     * <p>
     * 値を持つ行が 1 つも無い場合は、カラム名を 0 件のまま組み立てる（本体の {@link TableData} が、
     * 期待値の比較やデフォルト値の補完のときにテーブルの全カラムを使う）。
     * {@code fillDefaults} が {@code true} の場合、{@code dbInfo} はテーブルのカラムを取得できること。
     * </p>
     *
     * @param tableName    テーブル名
     * @param cols         カラム名（マーカーカラムを含む）
     * @param rawRows      各行の値（インタープリタに通す前のもの。並びは {@code cols} と同じ）
     * @param fillDefaults {@code true} の場合 {@link TableData#fillDefaultValues()} を適用する
     * @param interps      インタープリタ
     * @param source       例外メッセージに出す出所
     * @return TableData
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合
     */
    private TableData buildTableData(String tableName, List<String> cols, List<List<String>> rawRows,
                                     boolean fillDefaults, List<TestDataInterpreter> interps, String source) {
        List<String> dataColumns = new ArrayList<String>();
        List<Integer> dataColumnIndexes = new ArrayList<Integer>();
        for (int i = 0; i < cols.size(); i++) {
            if (!isMarker(cols.get(i))) {
                dataColumns.add(cols.get(i));
                dataColumnIndexes.add(i);
            }
        }
        // カラム名は YAML に書いたものだけを使い、dbInfo.getColumns から補わない
        // （変換ツールは、カラムを取得できない DbInfo で使うため）
        TableData td = new TableData(dbInfo, tableName, dataColumns.toArray(new String[0]), defaultValues);
        for (List<String> rawRow : rawRows) {
            List<String> values = new ArrayList<String>(dataColumnIndexes.size());
            for (int idx : dataColumnIndexes) {
                values.add(interpret(rawRow.get(idx), interps, source));
            }
            td.addRow(values);
        }
        if (fillDefaults) {
            td.fillDefaultValues();
        }
        return td;
    }

    /**
     * {@code list_maps} から指定 ID の行リストを組み立てる。
     *
     * <p>
     * 各行の Map のキーは、本体と同じくカラム名の辞書順とする。マーカーカラムは除く。
     * </p>
     *
     * @param yaml     YAML トップレベル Map
     * @param id       list_maps エントリの id
     * @param basePath 取得元パス
     * @return 行リスト（見つからない場合は空リスト）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合
     */
    public List<Map<String, String>> buildListMapRows(Map<String, Object> yaml, String id, String basePath) {
        List<TestDataInterpreter> interps = interpreterResolver.resolve(basePath);
        for (Object entry : getList(yaml, KEY_LIST_MAPS)) {
            Map<String, Object> map = castMap(entry);
            if (id.equals(toStr(map.get(FIELD_ID)))) {
                List<Object> rows = dropBlankRows(getList(map, FIELD_ROWS));
                List<String> columnNames = resolveColumns(rows);
                return buildListMapRows(columnNames, extractRows(rows, columnNames), interps,
                        YamlSection.entrySource(KEY_LIST_MAPS, FIELD_ID, id));
            }
        }
        return Collections.emptyList();
    }

    /**
     * 各行の値をインタープリタに通し、カラム名をキーとする Map の行リストを組み立てる。
     *
     * @param cols    カラム名（マーカーカラムを含む）
     * @param rawRows 各行の値（インタープリタに通す前のもの。並びは {@code cols} と同じ）
     * @param interps インタープリタ
     * @param source  例外メッセージに出す出所
     * @return 行リスト
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合
     */
    private List<Map<String, String>> buildListMapRows(List<String> cols, List<List<String>> rawRows,
                                                       List<TestDataInterpreter> interps, String source) {
        List<Map<String, String>> result = new ArrayList<Map<String, String>>();
        for (List<String> rawRow : rawRows) {
            Map<String, String> row = new TreeMap<String, String>();
            for (int i = 0; i < cols.size(); i++) {
                String col = cols.get(i);
                if (isMarker(col)) {
                    continue;
                }
                row.put(col, interpret(rawRow.get(i), interps, source));
            }
            result.add(row);
        }
        return result;
    }

    /**
     * 各行を、カラム名の並びにそろえた値（インタープリタに通す前のもの）のリストにする。
     * {@code rows} は {@link YamlSection#dropBlankRows} を通したものであること。
     *
     * @param rows        データ行のリスト
     * @param columnNames カラム名
     * @return 各行の値のリスト
     */
    private static List<List<String>> extractRows(List<Object> rows, List<String> columnNames) {
        List<List<String>> rawRows = new ArrayList<List<String>>();
        for (Object rowObj : rows) {
            Map<String, Object> rowMap = castMap(rowObj);
            List<String> rowValues = new ArrayList<String>(columnNames.size());
            for (String col : columnNames) {
                rowValues.add(objectToString(rowMap.get(col)));
            }
            rawRows.add(rowValues);
        }
        return rawRows;
    }

}
