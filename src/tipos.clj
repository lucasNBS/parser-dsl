(ns dsl.tipos)

(defn- declarar [{:keys [simbolos] :as estado} {:keys [nome tipo]}]
  (if (contains? simbolos nome)
    (update estado :erros conj {:erro (str "nome já declarado: " nome) :nome nome})
    (assoc-in estado [:simbolos nome] tipo)))

(defn- verificar-move [{:keys [simbolos] :as estado} alvo]
  (cond
    (not (contains? simbolos alvo))
    (update estado :erros conj
            {:erro (str "alvo de move não declarado: " alvo) :alvo alvo})

    (not= :entity (get simbolos alvo))
    (update estado :erros conj
            {:erro (str "move exige uma entity: " alvo) :alvo alvo})

    :else estado))

(defn- verificar-no [estado no]
  (cond
    ;; As ações usam os símbolos declarados no mundo.
    (contains? no :mundo)
    (reduce verificar-no (verificar-no estado (:mundo no)) (:acoes no))

    (contains? no :itens)
    (reduce verificar-no estado (:itens no))

    (= :move (:tipo no))
    (verificar-move estado (:alvo no))

    :else (declarar estado no)))

(defn check [ast env]
  (:erros (verificar-no {:simbolos env :erros []} ast)))
