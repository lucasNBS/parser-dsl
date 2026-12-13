(ns dsl.combinadores)

(defn p-falha [mensagem {:keys [pos]}]
  {:erro mensagem :pos pos})

(defn p-char [esperado]
  (fn [{:keys [fonte pos] :as estado}]
    (if (= esperado (get fonte pos))
      [esperado (update estado :pos inc)]
      (p-falha (str "esperava " (pr-str esperado)) estado))))

(defn p-string [literal]
  (fn [{:keys [fonte pos] :as estado}]
    (if (.startsWith ^String fonte ^String literal (int pos))
      [literal (update estado :pos + (count literal))]
      (p-falha (str "esperava " (pr-str literal)) estado))))

(defn p-regex [padrao descricao]
  (fn [{:keys [fonte pos] :as estado}]
    (let [matcher (re-matcher padrao fonte)]
      (.region matcher (int pos) (count fonte))
      (if (.lookingAt matcher)
        [(.group matcher) (assoc estado :pos (.end matcher))]
        (p-falha (str "esperava " descricao) estado)))))

(defn p-map [f parser]
  (fn [estado]
    (let [resultado (parser estado)]
      (if (vector? resultado)
        (let [[valor proximo] resultado]
          [(f valor) proximo])
        resultado))))

(defn p-seq [& parsers]
  (fn [estado]
    (reduce (fn [[valores atual] parser]
              (let [resultado (parser atual)]
                (if (vector? resultado)
                  (let [[valor proximo] resultado]
                    [(conj valores valor) proximo])
                  (reduced resultado))))
            [[] estado]
            parsers)))

(defn p-or [& parsers]
  (fn [estado]
    (or (reduce (fn [melhor-erro parser]
                  (let [resultado (parser estado)]
                    (cond
                      (vector? resultado) (reduced resultado)
                      (nil? melhor-erro) resultado
                      (> (:pos resultado) (:pos melhor-erro)) resultado
                      (< (:pos resultado) (:pos melhor-erro)) melhor-erro
                      :else (update melhor-erro :erro str " ou " (:erro resultado)))))
                nil
                parsers)
        (p-falha "nenhuma alternativa disponível" estado))))

(defn p-many [parser]
  (fn [estado]
    (letfn [(repetir [valores atual]
              (let [resultado (parser atual)]
                (if (vector? resultado)
                  (let [[valor proximo] resultado]
                    (if (> (:pos proximo) (:pos atual))
                      (recur (conj valores valor) proximo)
                      (p-falha "o parser repetido precisa avançar" atual)))
                  (if (> (:pos resultado) (:pos atual))
                    resultado
                    [valores atual]))))]
      (repetir [] estado))))

(defn p-many1 [parser]
  (p-map (fn [[primeiro restantes]] (into [primeiro] restantes))
         (p-seq parser (p-many parser))))

(defn p-optional [parser]
  (fn [estado]
    (let [resultado (parser estado)]
      (if (and (map? resultado) (= (:pos resultado) (:pos estado)))
        [nil estado]
        resultado))))

(def p-spaces (p-regex #"\s*" "espaço"))

(defn token [parser]
  (p-map first (p-seq parser p-spaces)))
