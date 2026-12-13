# Parser da DSL

O programa lê um arquivo DSL pela entrada padrão, constrói a árvore sintática abstrata (AST), verifica os tipos e traduz programas válidos para JSON.

## Preparação

Instale o Docker com Docker Compose e inicie o serviço do Docker. Execute todos os comandos na raiz do projeto, onde está o arquivo `docker-compose.yml`. O Clojure roda no contêiner. O primeiro uso precisa de internet para baixar a imagem e as dependências.

```bash
docker compose build clojure
```

## Demonstração

Os três programas usam a mesma arena de 10 por 10 e uma única estrutura chamada `muro`. Cada variação altera apenas uma linha ou acrescenta um comando.

### 1. Programa válido

[Veja o arquivo válido](exemplos/valido.dsl). O muro começa em (2, 3), tem largura 1 e altura 4. O mundo pode terminar sem ações.

```text
world arena {
  size 10 10
  friction 0.2
  structure muro {
    origin 2 3
    size 1 4
  }
}
```

```bash
docker compose run --rm -T -w /app/src -e LC_ALL=C.UTF-8 clojure clojure -M main.clj < exemplos/valido.dsl
```

O terminal exibe a AST e o JSON. A lista de ações fica vazia (`"acoes":[]`).

### 2. Erro de sintaxe

No [exemplo com erro de sintaxe](exemplos/erro-sintaxe.dsl), a linha 6 contém `size 1 x`. O segundo valor de `size` precisa ser um inteiro. O parser para no `x`, na coluna 12, antes da verificação de tipos.

```bash
docker compose run --rm -T -w /app/src -e LC_ALL=C.UTF-8 clojure clojure -M main.clj < exemplos/erro-sintaxe.dsl
```

A mensagem indica a linha 6, a coluna 12 e o motivo `esperava um dígito`.

### 3. Erro de tipo

O [exemplo com erro de tipo](exemplos/erro-tipo.dsl) acrescenta `move muro 4 6` depois do fechamento do mundo. O parser reconhece a ação e o verificador encontra o nome `muro`, mas ele foi declarado como `structure`. Apenas uma `entity` pode ser movida.

```bash
docker compose run --rm -T -w /app/src -e LC_ALL=C.UTF-8 clojure clojure -M main.clj < exemplos/erro-tipo.dsl
```

```text
Erro de tipo — move exige uma entity: muro
```

## Outros programas

Para executar o [exemplo completo](exemplos/exemplo.dsl), use o comando abaixo. Para testar outro arquivo, troque o caminho depois de `<`.

```bash
docker compose run --rm -T -w /app/src -e LC_ALL=C.UTF-8 clojure clojure -M main.clj < exemplos/exemplo.dsl
```

A opção `-T` permite redirecionar a entrada padrão, `-w /app/src` define o diretório de execução e `LC_ALL=C.UTF-8` preserva os acentos das mensagens.

## Testes

```bash
echo ':testes' | docker compose run --rm -T -w /app/src -e LC_ALL=C.UTF-8 clojure clojure -M main.clj
```

Confira se o resumo termina com `0 failures, 0 errors.`.
