(ns dsl.parser)

(alias 'c 'dsl.combinadores)

(defn palavra-chave [literal]
  (let [parser (c/p-string literal)]
    (c/token
      (fn [estado]
        (let [resultado (parser estado)]
          (if (vector? resultado)
            (let [[_ proximo] resultado
                  seguinte (get (:fonte proximo) (:pos proximo))]
              (if (re-matches #"[a-z0-9]" (str seguinte))
                (c/p-falha (str "esperava " (pr-str literal)) estado)
                resultado))
            resultado))))))

(def p-abre (c/token (c/p-char \{)))
(def p-fecha (c/token (c/p-char \})))

(def p-letter (c/p-regex #"[a-z]" "uma letra minúscula"))
(def p-digit (c/p-regex #"[0-9]" "um dígito"))
(def p-digits (c/p-map #(apply str %) (c/p-many1 p-digit)))
(def p-name
  (c/token (c/p-map (fn [[inicial restante]] (apply str inicial restante))
                (c/p-seq p-letter (c/p-many (c/p-or p-letter p-digit))))))
(def p-int (c/token (c/p-map bigint p-digits)))
(def p-float
  (c/token (c/p-map (fn [[inteira ponto decimal]]
                  (bigdec (str inteira ponto decimal)))
                (c/p-seq p-digits (c/p-char \.) p-digits))))

(defn campo-com-par [literal]
  (c/p-map (fn [[_ x y]] [x y])
         (c/p-seq (palavra-chave literal) p-int p-int)))

(defn campo-com-valor [literal parser]
  (c/p-map second (c/p-seq (palavra-chave literal) parser)))

(def p-size (campo-com-par "size"))
(def p-origin (campo-com-par "origin"))
(def p-friction (campo-com-valor "friction" p-float))
(def p-radius (campo-com-valor "radius" p-int))
(def p-weight (campo-com-valor "weight" p-int))

(def p-entity
  (c/p-map (fn [[_ nome _ origem raio peso _]]
           {:tipo :entity :nome nome :origem origem :raio raio :peso peso})
         (c/p-seq (palavra-chave "entity") p-name p-abre
                p-origin p-radius p-weight p-fecha)))

(defn p-retangulo [tipo]
  (c/p-map (fn [[_ nome _ origem tamanho _]]
           {:tipo tipo :nome nome :origem origem :tamanho tamanho})
         (c/p-seq (palavra-chave (name tipo)) p-name p-abre
                p-origin p-size p-fecha)))

(def p-area (p-retangulo :area))
(def p-structure (p-retangulo :structure))
(def p-world-item (c/p-or p-entity p-area p-structure))

(def p-world
  (c/p-map (fn [[_ nome _ tamanho atrito itens _]]
           {:nome nome :tamanho tamanho :atrito atrito :itens itens})
         (c/p-seq (palavra-chave "world") p-name p-abre
                p-size p-friction (c/p-many p-world-item) p-fecha)))

(def p-action
  (c/p-map (fn [[_ alvo x y]]
           {:tipo :move :alvo alvo :coordenadas [x y]})
         (c/p-seq (palavra-chave "move") p-name p-int p-int)))

(defn p-fim [{:keys [fonte pos] :as estado}]
  (if (= (count fonte) pos)
    [nil estado]
    (c/p-falha "esperava o fim da entrada" estado)))

(def p-program
  (c/p-map (fn [[_ mundo acoes _]] {:mundo mundo :acoes acoes})
         (c/p-seq c/p-spaces p-world (c/p-many p-action) p-fim)))

(defn analisar [fonte]
  (let [resultado (p-program {:fonte fonte :pos 0})]
    (if (vector? resultado)
      {:ast (first resultado)}
      (let [prefixo (subs fonte 0 (:pos resultado))]
        (assoc resultado
               :linha (inc (count (re-seq #"\r\n|\r|\n" prefixo)))
               :coluna (- (count prefixo)
                          (max (.lastIndexOf prefixo "\n")
                               (.lastIndexOf prefixo "\r"))))))))
