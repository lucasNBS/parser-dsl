(ns dsl.tradutor
  (:require [clojure.string :as str]))

(defn- json-string [valor]
  (str "\""
       (apply str
              (map (fn [caractere]
                     (case caractere
                       \" "\\\""
                       \\ "\\\\"
                       (if (< (int caractere) 32)
                         (format "\\u%04x" (int caractere))
                         caractere)))
                   valor))
       "\""))

(defn traduzir-json [valor]
  (cond
    (map? valor)
    (str "{" (str/join "," (map (fn [[chave dado]]
                                  (str (json-string (name chave)) ":" (traduzir-json dado)))
                                valor)) "}")

    (vector? valor) (str "[" (str/join "," (map traduzir-json valor)) "]")
    (keyword? valor) (json-string (name valor))
    (string? valor) (json-string valor)
    (number? valor) (str valor)))
