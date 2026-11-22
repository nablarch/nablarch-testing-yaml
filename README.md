# nablarch-testing-yaml

## このリポジトリの目的

Nablarch Testing Framework（NTF）で、Excel 形式の代わりに YAML 形式のテストデータを読み込めるようにするリポジトリです。

利用方法（依存関係の追加、コンポーネントの設定、テストデータの書き方）は、Nablarch の解説書のテスティングフレームワークの章（「テストデータの形式をYAMLに変更する」と「テストデータの書き方」）を参照してください。

## このリポジトリの責務

- NTF が YAML 形式のテストデータを読み込むためのパーサ（`YamlTestDataParser`）を提供する。
- テストデータ変換ツール（[nablarch-testing-converter](https://github.com/nablarch/nablarch-testing-converter)）が YAML 形式のテストデータを読み書きするための部品（スキーマと、YAML から NTF のデータを組み立てる処理）を提供する。

## 変更時の注意事項

`YamlTestDataParser` は、NTF 本体（[nablarch-testing](https://github.com/nablarch/nablarch-testing)）と同じパッケージに置き、本体のパッケージプライベートのメソッドを使っています。本体の変更でこのリポジトリが壊れていないかは、CI でこのリポジトリのテストを流して検知します。

## 実行方法

リポジトリのルートディレクトリ（`pom.xml` のあるディレクトリ）で、次のコマンドを実行します。

| 目的 | コマンド |
|---|---|
| テスト | `mvn test` |
| BUILD | `mvn clean package` |
