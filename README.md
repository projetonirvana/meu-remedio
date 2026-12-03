<p align="center">
  <img src="docs/logo.png" alt="Logo do Meu Remédio" width="160">
</p>

<h1 align="center">Meu Remédio</h1>

<p align="center">
  Lembretes de remédio para toda a família, com alarme, confirmação de dose e relatórios.
</p>

<p align="center">
  <img alt="Plataforma Android" src="https://img.shields.io/badge/plataforma-Android-3DDC84">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF">
  <img alt="Status" src="https://img.shields.io/badge/status-em%20desenvolvimento-orange">
</p>

---

## Sobre

O **Meu Remédio** é um app Android para quem cuida da saúde da família. Você cadastra os filhos e as outras pessoas da casa, registra os remédios de cada um, e o app avisa na hora certa, com notificação e alarme.

Cada dose precisa ser confirmada com o botão **"Dei a dose"**. Se ninguém confirmar, o app avisa de novo. Tudo fica registrado, então dá para ver o que foi dado, o que ficou para trás e o histórico de tratamentos de cada pessoa.

## Funcionalidades

### Família
- Cadastro de várias pessoas (filhos, pais, avós…) com nome, data de nascimento, parentesco e cor
- Idade calculada automaticamente pela data de nascimento
- Controle individual: cada pessoa tem seus remédios, doses e histórico

### Remédios
- Cadastro com nome, dosagem (ml, gotas, comprimido ou mg), vezes ao dia e quantidade de dias
- Data de término calculada a partir do início e da duração
- **Horários sugeridos:** o app divide o dia em intervalos iguais a partir da primeira dose (ex.: 4x ao dia → 06:00, 12:00, 18:00, 00:00)
- **Horários personalizados:** qualquer horário pode ser ajustado à mão
- Campo de observações (ex.: "dar após o almoço")

### Lembretes e alarme
- Notificação e alarme em tela cheia no horário da dose
- Confirmação com **"Dei a dose"** direto no alarme, na notificação ou no app
- **Reavisos automáticos** quando a dose não é confirmada:
  - 1º aviso + alarme no horário (ex.: 14:00)
  - 2º aviso 3 minutos depois (14:03)
  - 3º e último aviso 5 minutos depois (14:08)
- Ao confirmar, os avisos que faltam são cancelados
- Uma dose sem confirmação até a próxima do mesmo remédio entra no relatório como **Não dada**

### Relatórios
- **Relatório por remédio:** mini dashboard com dias concluídos × dias que faltam, total de doses dadas, não dadas e restantes, faixa de status por dia e o registro de cada dose com o horário em que foi confirmada
- **Histórico por pessoa:** todos os tratamentos com Remédio, Período (início/fim), Idade na época e Dosagem
- **Filtros:** por nome do remédio, período, faixa de idade e dosagem (unidade e vezes ao dia)
- Exportação do histórico em PDF (útil para levar ao pediatra)

### Ajustes
- Tema **claro**, **escuro** ou seguindo o sistema
- Som e vibração do alarme (abre os ajustes do canal de notificação do Android)
- Tempo do 1º e do 2º reaviso
- Primeira dose padrão e opção de evitar horários de madrugada (22h–06h) nas sugestões
- Status das permissões do Android, com atalho para liberar

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Kotlin |
| Interface | Jetpack Compose + Material 3 (tema claro/escuro) |
| Arquitetura | MVVM + repositório |
| Banco de dados local | Room |
| Injeção de dependência | Manual (`AppContainer`) |
| Alarmes | AlarmManager (`setExactAndAllowWhileIdle`) + notificação insistente e tela cheia |
| Reagendamento após reinício | BroadcastReceiver de `BOOT_COMPLETED`, troca de hora e fuso |
| Preferências | DataStore |
| Exportação | `PdfDocument` nativo do Android + compartilhamento via `FileProvider` |

## Permissões do Android

| Permissão | Para quê |
|---|---|
| `POST_NOTIFICATIONS` | Mostrar os lembretes (Android 13+) |
| `SCHEDULE_EXACT_ALARM` | Tocar o alarme no minuto certo (no Android 14+ é liberada nos ajustes do sistema; o app mostra o atalho) |
| `USE_FULL_SCREEN_INTENT` | Abrir o alarme em tela cheia com o celular bloqueado |
| `RECEIVE_BOOT_COMPLETED` | Reagendar os alarmes quando o celular reinicia |
| `VIBRATE` | Vibrar junto com o alarme |

Os dados ficam **apenas no aparelho**. O app não pede conta, não exige internet e não envia informações para servidores.

## Download

O APK é gerado automaticamente pelo GitHub Actions:

- **Releases:** a última versão fica em [Releases](https://github.com/projetonirvana/meu-remedio/releases), com link direto para baixar no celular.
- **Cada commit na `main`:** o APK também fica como artefato na aba [Actions](https://github.com/projetonirvana/meu-remedio/actions).

Para publicar uma nova Release, faça um commit na `main` com `[release]` na mensagem (ex.: `v1.0.1 [release]`) ou crie uma tag `v*`.

### Assinatura do APK

Para que uma versão nova instale por cima da anterior, todas precisam ser assinadas com a mesma chave. Configure estes *secrets* no repositório (Settings → Secrets and variables → Actions):

| Secret | Conteúdo |
|---|---|
| `KEYSTORE_BASE64` | Arquivo `.jks` em base64 (`base64 -w0 release.jks`) |
| `KEYSTORE_PASSWORD` | Senha da keystore |
| `KEY_ALIAS` | Alias da chave |
| `KEY_PASSWORD` | Senha da chave |

Sem esses secrets, o APK é assinado com uma chave de debug, que muda a cada build. Nesse caso, para atualizar é preciso desinstalar a versão anterior (o que apaga os dados do app).

## Requisitos

- Android 8.0 (API 26) ou superior
- Para compilar: Android Studio (versão estável recente) ou JDK 17+ com o Android SDK (API 35)

## Como rodar o projeto

```bash
git clone https://github.com/projetonirvana/meu-remedio.git
cd meu-remedio
./gradlew installDebug
```

Ou abra a pasta no Android Studio e clique em **Run**.

Para rodar os testes de unidade:

```bash
./gradlew testDebugUnitTest
```

## Estrutura do projeto

```
app/src/main/java/com/projetonirvana/meuremedio/
├── MeuRemedioApp.kt        # Application + AppContainer (dependências)
├── alarm/                  # AlarmManager, notificações e receivers (alarme, "Dei a dose", reinício)
├── data/                   # Room (pessoas, remédios, doses), DataStore e repositório
├── domain/Schedule.kt      # Sugestão de horários, geração das doses, status e reavisos
├── ui/                     # Telas em Compose: início, pessoa, remédio, histórico, ajustes e alarme
└── util/Format.kt          # Datas, horários e idade em português
```

## Roadmap

- [x] Cadastro de pessoas e remédios
- [x] Sugestão e edição de horários
- [x] Alarme, notificações e reavisos
- [x] Confirmação de dose e registro
- [x] Relatório por remédio (dashboard)
- [x] Histórico por pessoa com filtros
- [x] Exportação em PDF
- [x] Tema claro e escuro
- [ ] Testes em aparelhos reais (Android 8 a 15)
- [ ] Backup e restauração dos dados
- [ ] Publicação na Play Store

## Aviso importante

O Meu Remédio é uma ferramenta de **organização e lembrete**. Ele não substitui a orientação de médicos ou farmacêuticos. Siga sempre a prescrição e, em caso de dúvida sobre dose ou horário, fale com um profissional de saúde.

## Licença

Distribuído sob a licença MIT. Veja o arquivo [LICENSE](LICENSE).
