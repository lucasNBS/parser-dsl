(ns dsl.main
  (:require [clojure.string :as str]
            [clojure.test :as test]))

(load-file "combinadores.clj")
(load-file "parser.clj")
(load-file "tipos.clj")
(load-file "tradutor.clj")

(alias 'parser 'dsl.parser)
(alias 'tipos 'dsl.tipos)
(alias 'tradutor 'dsl.tradutor)

(defn processar [fonte]
  (let [{:keys [ast] :as resultado} (parser/analisar fonte)]
    (if ast
      (let [erros (tipos/check ast {})]
        (if (seq erros)
          {:status :erro-de-tipo :erros erros}
          {:status :ok :ast ast :json (tradutor/traduzir-json ast)}))
      (assoc resultado :status :erro-de-sintaxe))))

(defn exibir [{:keys [status ast json erro pos linha coluna erros]}]
  (case status
    :ok
    (do
      (println "AST" (pr-str ast))
      (println "JSON" json))

    :erro-de-sintaxe
    (println (str "Erro de sintaxe na linha " linha
                  ", coluna " coluna " (índice " pos ") — " erro))

    :erro-de-tipo
    (println (str/join "\n" (map #(str "Erro de tipo — " (:erro %)) erros)))))

(defn executar-testes []
  (load-file "testes.clj")
  (let [{:keys [fail error]} (test/run-tests 'dsl.testes)]
    (when (pos? (+ fail error))
      (System/exit 1))))

(defn -main []
  (let [fonte (slurp *in*)]
    (cond
      (= ":testes" (str/trim fonte))
      (executar-testes)

      (str/blank? fonte)
      (println "Envie um programa da DSL pela entrada padrão. Para rodar os testes, envie :testes.")

      :else
      (exibir (processar fonte)))))

(-main)
