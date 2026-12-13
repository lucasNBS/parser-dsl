(ns dsl.testes
  (:require [clojure.test :refer [deftest is testing are]]))

(alias 'c 'dsl.combinadores)
(alias 'parser 'dsl.parser)
(alias 'tipos 'dsl.tipos)
(alias 'tradutor 'dsl.tradutor)
(alias 'app 'dsl.main)

(def mundo-exemplo
  "world arena {
  size 20 10
  friction 0.2
  entity caixa {
    origin 2 3
    radius 1
    weight 5
  }
  area chegada {
    origin 15 0
    size 5 10
  }
  structure muro {
    origin 8 0
    size 1 7
  }
}")

(def exemplo-valido (str mundo-exemplo "\nmove caixa 4 6"))
(def exemplo-sintaxe (str mundo-exemplo "\nmove caixa 4"))
(def exemplo-tipo (str mundo-exemplo "\nmove muro 4 6"))

(defn aplicar [parser fonte]
  (parser {:fonte fonte :pos 0}))

(deftest combinadores
  (testing "literais, sequência e transformação"
    (is (= [\a {:fonte "ab" :pos 1}] (aplicar (c/p-char \a) "ab")))
    (is (= 0 (:pos (aplicar (c/p-char \b) "ab"))))
    (is (= "ab" (first (aplicar (c/p-string "ab") "abc"))))
    (is (= 0 (:pos (aplicar (c/p-string "ab") "ac"))))
    (is (= "ab" (first (aplicar (c/p-map #(apply str %) (c/p-seq (c/p-char \a) (c/p-char \b))) "abc"))))
    (is (= 1 (:pos (aplicar (c/p-seq (c/p-char \a) (c/p-char \b)) "ac")))))
  (testing "alternativas, repetição e opcional"
    (is (= "a" (first (aplicar (c/p-or (c/p-string "a") (c/p-string "ab")) "ab"))))
    (is (= "ab" (first (aplicar (c/p-or (c/p-string "ab") (c/p-string "a")) "ab"))))
    (is (= [\a \a] (first (aplicar (c/p-many (c/p-char \a)) "aab"))))
    (is (= [] (first (aplicar (c/p-many (c/p-char \a)) "b"))))
    (is (= 0 (:pos (aplicar (c/p-many c/p-spaces) "b"))))
    (is (= 1 (:pos (aplicar (c/p-many (c/p-seq (c/p-char \a) (c/p-char \b))) "ac"))))
    (is (= [\a] (first (aplicar (c/p-many1 (c/p-char \a)) "ab"))))
    (is (= 0 (:pos (aplicar (c/p-many1 (c/p-char \a)) "b"))))
    (is (= [nil {:fonte "b" :pos 0}] (aplicar (c/p-optional (c/p-char \a)) "b")))
    (is (= \a (first (aplicar (c/p-optional (c/p-char \a)) "a"))))
    (is (= 1 (:pos (aplicar (c/p-optional (c/p-seq (c/p-char \a) (c/p-char \b))) "ac")))))
  (testing "regex a partir da posição atual"
    (is (= "12" (first (aplicar (c/p-regex #"[0-9]+" "dígitos") "12ab"))))
    (is (= 0 (:pos (aplicar (c/p-regex #"[0-9]+" "dígitos") "ab12"))))
    (is (= 2 (:pos (second (aplicar c/p-spaces " \tx")))))))

(deftest sintaxe
  (let [ast (:ast (parser/analisar exemplo-valido))]
    (is (= {:nome "arena" :tamanho [20 10] :atrito 0.2M}
           (dissoc (:mundo ast) :itens)))
    (is (= [:entity :area :structure] (mapv :tipo (get-in ast [:mundo :itens]))))
    (is (= [{:tipo :move :alvo "caixa" :coordenadas [4 6]}] (:acoes ast))))
  (is (= {:mundo {:nome "a1" :tamanho [0 2] :atrito 0.0M :itens []} :acoes []}
         (:ast (parser/analisar "\n world a1 { size 00 2 friction 0.0 }\t"))))
  (is (= 2 (count (get-in (parser/analisar (str exemplo-valido "\nmove caixa 1 2"))
                           [:ast :acoes]))))
  (is (= {:erro "esperava um dígito" :pos (count exemplo-sintaxe)
          :linha 18 :coluna 13}
         (parser/analisar exemplo-sintaxe)))
  (are [fonte] (contains? (parser/analisar fonte) :erro)
    "world Arena { size 20 10 friction 0.2 }"
    "world a { size -1 10 friction 0.2 }"
    "world a { size 20 10 friction 2 }"
    "world a { size 20 10 friction 0. }"
    "world a { size 20 10 friction 0.2 entity e { origin 1 2 weight 5 } }"
    "world a { friction 0.2 size 20 10 }"
    "world1 { size 20 10 friction 0.2 }"
    (str exemplo-valido " lixo"))
  (is (= 999999999999999999999999N
         (first (aplicar parser/p-int "999999999999999999999999")))))

(deftest ordem-dos-erros
  (let [ast (:ast (parser/analisar (str mundo-exemplo "\nmove muro 1 2\nmove outro 3 4")))]
    (is (= [{:erro "nome já declarado: caixa" :nome "caixa"}
            {:erro "move exige uma entity: muro" :alvo "muro"}
            {:erro "alvo de move não declarado: outro" :alvo "outro"}]
           (tipos/check ast {"caixa" :entity})))))

(deftest tipos-e-traducao
  (is (= [] (tipos/check (:ast (parser/analisar exemplo-valido)) {})))
  (is (= [{:erro "move exige uma entity: muro" :alvo "muro"}]
         (tipos/check (:ast (parser/analisar exemplo-tipo)) {})))
  (let [ast (:ast (parser/analisar (str mundo-exemplo "\nmove outro 1 2\nmove chegada 4 1")))]
    (is (= ["outro" "chegada"] (mapv :alvo (tipos/check ast {}))))
    (is (= ["chegada"] (mapv :alvo (tipos/check ast {"outro" :entity})))))
  (let [ast (:ast (parser/analisar "world a { size 3 3 friction 0.0
                              area a1 { origin 0 0 size 1 1 }
                              entity a1 { origin 0 0 radius 1 weight 2 } }"))]
    (is (= [{:erro "nome já declarado: a1" :nome "a1"}] (tipos/check ast {}))))
  (is (= "{\"tipo\":\"move\",\"alvo\":\"caixa\",\"coordenadas\":[4,6]}"
         (tradutor/traduzir-json {:tipo :move :alvo "caixa" :coordenadas [4N 6N]})))
  (is (= "\"linha\\u000a\\\"\\\\\"" (tradutor/traduzir-json "linha\n\"\\")))
  (is (= [:ok :erro-de-sintaxe :erro-de-tipo]
         (mapv (comp :status app/processar) [exemplo-valido exemplo-sintaxe exemplo-tipo]))))
