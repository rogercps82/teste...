package com.example.features.obd

import java.util.Locale

/**
 * Catálogo 100% offline em português simples para explicação de códigos de falha OBD-II (DTCs)
 * com foco em diagnósticos comuns do Renault Sandero 1.0 2011 (D4D) e padrão SAE J2012.
 */
object ObdDtcPortugueseCatalog {

    private data class DtcTemplate(
        val title: String,
        val meaning: String,
        val relatedSystem: String,
        val vehicleCheckAdvice: String,
        val severity: ObdDtcSeverity
    )

    private val KNOWN_CODES: Map<String, DtcTemplate> = mapOf(
        "P0105" to DtcTemplate(
            title = "Falha no sensor de pressão do coletor (MAP)",
            meaning = "A central eletrônica detectou leitura inconsistente de pressão ou vácuo no coletor de admissão.",
            relatedSystem = "Admissão de ar e sensor MAP",
            vehicleCheckAdvice = "Verificar o veículo em oficina: revisar conector, mangueira de vácuo e sensor MAP.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0106" to DtcTemplate(
            title = "Faixa/desempenho irregular no sensor MAP",
            meaning = "A pressão medida no coletor está fora do esperado para a rotação e abertura do acelerador.",
            relatedSystem = "Admissão de ar e sensor MAP",
            vehicleCheckAdvice = "Verificar o veículo: possível entrada falsa de ar, sujeira no corpo de borboleta ou falha no MAP.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0107" to DtcTemplate(
            title = "Sinal baixo no sensor MAP",
            meaning = "A tensão do sensor de pressão do coletor ficou abaixo do mínimo normal.",
            relatedSystem = "Chicote e sensor MAP",
            vehicleCheckAdvice = "Verificar chicote elétrico, aterramento e sensor MAP.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0108" to DtcTemplate(
            title = "Sinal alto no sensor MAP",
            meaning = "A tensão do sensor de pressão do coletor ficou acima do máximo normal.",
            relatedSystem = "Chicote e sensor MAP",
            vehicleCheckAdvice = "Verificar chicote, conector ou possível dano no sensor MAP.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0110" to DtcTemplate(
            title = "Falha no sensor de temperatura do ar (IAT)",
            meaning = "Leitura incorreta da temperatura do ar que entra no motor.",
            relatedSystem = "Admissão de ar",
            vehicleCheckAdvice = "Verificar conector e sensor de temperatura do ar na caixa/coletor de admissão.",
            severity = ObdDtcSeverity.LOW
        ),
        "P0112" to DtcTemplate(
            title = "Sinal baixo na temperatura do ar (IAT)",
            meaning = "O sinal elétrico indica temperatura extremamente alta ou curto-circuito para o terra.",
            relatedSystem = "Sensor IAT e chicote",
            vehicleCheckAdvice = "Verificar fiação e conector do sensor de temperatura do ar.",
            severity = ObdDtcSeverity.LOW
        ),
        "P0113" to DtcTemplate(
            title = "Sinal alto na temperatura do ar (IAT)",
            meaning = "Circuito aberto ou sensor desconectado na leitura do ar de admissão.",
            relatedSystem = "Sensor IAT e chicote",
            vehicleCheckAdvice = "Verificar se o conector do sensor de ar está encaixado ou com fio partido.",
            severity = ObdDtcSeverity.LOW
        ),
        "P0115" to DtcTemplate(
            title = "Falha no sensor de temperatura do motor",
            meaning = "A central não está recebendo leitura confiável da temperatura do líquido de arrefecimento.",
            relatedSystem = "Sistema de arrefecimento",
            vehicleCheckAdvice = "Verificar o veículo com prioridade: pode afetar partida a frio e acionamento da ventoinha.",
            severity = ObdDtcSeverity.URGENT
        ),
        "P0117" to DtcTemplate(
            title = "Sinal baixo no sensor de temperatura do motor",
            meaning = "Sinal elétrico abaixo do normal, indicando possível curto no sensor ou fiação.",
            relatedSystem = "Sensor de temperatura e arrefecimento",
            vehicleCheckAdvice = "Verificar sensor de temperatura e nível do reservatório de água.",
            severity = ObdDtcSeverity.URGENT
        ),
        "P0118" to DtcTemplate(
            title = "Sinal alto no sensor de temperatura do motor",
            meaning = "Circuito aberto no sensor de temperatura ou mau contato no plugue.",
            relatedSystem = "Sensor de temperatura e arrefecimento",
            vehicleCheckAdvice = "Verificar chicote do sensor e observar a temperatura real no painel.",
            severity = ObdDtcSeverity.URGENT
        ),
        "P0120" to DtcTemplate(
            title = "Falha no sensor de posição do acelerador (TPS)",
            meaning = "A central identificou inconsistência na leitura do pedal ou corpo de borboleta.",
            relatedSystem = "Acelerador / Corpo de borboleta",
            vehicleCheckAdvice = "Verificar o veículo: pode causar perda de força ou marcha lenta irregular.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0130" to DtcTemplate(
            title = "Falha na sonda lambda (Banco 1 Sensor 1)",
            meaning = "A leitura dos gases de escape antes do catalisador está irregular.",
            relatedSystem = "Injeção e escapamento (Sonda Lambda)",
            vehicleCheckAdvice = "Verificar o veículo: pode aumentar o consumo de combustível.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0135" to DtcTemplate(
            title = "Aquecedor da sonda lambda (Sensor 1)",
            meaning = "Falha no circuito de aquecimento rápido da sonda lambda pré-catalisador.",
            relatedSystem = "Escapamento e controle de emissões",
            vehicleCheckAdvice = "Verificar fusível, conector e resistência do aquecedor da sonda.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0141" to DtcTemplate(
            title = "Aquecedor da sonda lambda traseira (Sensor 2)",
            meaning = "Circuito de aquecimento da sonda pós-catalisador apresentou falha.",
            relatedSystem = "Escapamento e catalisador",
            vehicleCheckAdvice = "Recomenda-se revisão na próxima manutenção.",
            severity = ObdDtcSeverity.LOW
        ),
        "P0170" to DtcTemplate(
            title = "Ajuste de mistura combustível/ar irregular",
            meaning = "A injeção precisou compensar além do normal a quantidade de combustível.",
            relatedSystem = "Sistema de combustível e admissão",
            vehicleCheckAdvice = "Verificar qualidade do combustível, velas, bicos e possíveis entradas de ar.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0171" to DtcTemplate(
            title = "Mistura muito pobre (excesso de ar / falta de combustível)",
            meaning = "Há mais ar do que combustível na queima do motor.",
            relatedSystem = "Alimentação de combustível e admissão",
            vehicleCheckAdvice = "Verificar o veículo: bomba de combustível, filtro, bicos, entrada falsa de ar ou combustível.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0172" to DtcTemplate(
            title = "Mistura muito rica (excesso de combustível)",
            meaning = "O motor está recebendo combustível em excesso em relação ao ar admitido.",
            relatedSystem = "Alimentação de combustível e ignição",
            vehicleCheckAdvice = "Verificar bicos injetores, regulador de pressão, velas e filtro de ar.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0201" to DtcTemplate("Falha no circuito do injetor cilindro 1", "Problema elétrico ou no bico injetor do 1º cilindro.", "Injeção eletrônica", "Verificar veículo: pode causar falhamento e perda de potência.", ObdDtcSeverity.URGENT),
        "P0202" to DtcTemplate("Falha no circuito do injetor cilindro 2", "Problema elétrico ou no bico injetor do 2º cilindro.", "Injeção eletrônica", "Verificar veículo: pode causar falhamento e perda de potência.", ObdDtcSeverity.URGENT),
        "P0203" to DtcTemplate("Falha no circuito do injetor cilindro 3", "Problema elétrico ou no bico injetor do 3º cilindro.", "Injeção eletrônica", "Verificar veículo: pode causar falhamento e perda de potência.", ObdDtcSeverity.URGENT),
        "P0204" to DtcTemplate("Falha no circuito do injetor cilindro 4", "Problema elétrico ou no bico injetor do 4º cilindro.", "Injeção eletrônica", "Verificar veículo: pode causar falhamento e perda de potência.", ObdDtcSeverity.URGENT),
        "P0300" to DtcTemplate(
            title = "Falha de combustão aleatória/múltipla",
            meaning = "Um ou mais cilindros não estão queimando o combustível corretamente.",
            relatedSystem = "Ignição e combustão (velas, cabos, bobina, bicos)",
            vehicleCheckAdvice = "Verificar o veículo com urgência para evitar danos ao catalisador.",
            severity = ObdDtcSeverity.URGENT
        ),
        "P0301" to DtcTemplate("Falha de combustão no cilindro 1", "Falha de queima detectada especificamente no cilindro 1.", "Ignição / injeção", "Verificar velas, cabos, bobina e bico do cilindro 1.", ObdDtcSeverity.URGENT),
        "P0302" to DtcTemplate("Falha de combustão no cilindro 2", "Falha de queima detectada especificamente no cilindro 2.", "Ignição / injeção", "Verificar velas, cabos, bobina e bico do cilindro 2.", ObdDtcSeverity.URGENT),
        "P0303" to DtcTemplate("Falha de combustão no cilindro 3", "Falha de queima detectada especificamente no cilindro 3.", "Ignição / injeção", "Verificar velas, cabos, bobina e bico do cilindro 3.", ObdDtcSeverity.URGENT),
        "P0304" to DtcTemplate("Falha de combustão no cilindro 4", "Falha de queima detectada especificamente no cilindro 4.", "Ignição / injeção", "Verificar velas, cabos, bobina e bico do cilindro 4.", ObdDtcSeverity.URGENT),
        "P0325" to DtcTemplate(
            title = "Sensor de detonação (KS)",
            meaning = "Sinal ausente ou incorreto do sensor que identifica batida de pino no motor.",
            relatedSystem = "Controle de ponto de ignição",
            vehicleCheckAdvice = "Verificar sensor de detonação e qualidade do combustível.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0335" to DtcTemplate(
            title = "Sensor de rotação do virabrequim (CKP)",
            meaning = "Falha no sinal que informa à central o giro e a posição do motor.",
            relatedSystem = "Sensor de rotação / Ignição",
            vehicleCheckAdvice = "Verificar com urgência: pode impedir o carro de ligar ou fazê-lo apagar andando.",
            severity = ObdDtcSeverity.URGENT
        ),
        "P0340" to DtcTemplate(
            title = "Sensor de fase do comando de válvulas (CMP)",
            meaning = "Sinal do sensor de fase ausente ou fora de sincronismo.",
            relatedSystem = "Sincronismo e ignição",
            vehicleCheckAdvice = "Verificar sensor de fase e sincronismo da correia dentada.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0420" to DtcTemplate(
            title = "Eficiência do catalisador abaixo do esperado",
            meaning = "O catalisador não está convertendo os gases de escape com a eficiência ideal.",
            relatedSystem = "Escapamento e catalisador",
            vehicleCheckAdvice = "Verificar o veículo: checar sondas lambda, escapamento e estado do catalisador.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0443" to DtcTemplate(
            title = "Válvula de purga do cânister",
            meaning = "Falha elétrica no controle da válvula que reaproveita vapores do tanque.",
            relatedSystem = "Controle de emissões evaporativas",
            vehicleCheckAdvice = "Verificar válvula do cânister e fiação elétrica.",
            severity = ObdDtcSeverity.LOW
        ),
        "P0500" to DtcTemplate(
            title = "Sensor de velocidade do veículo (VSS)",
            meaning = "A central eletrônica não recebeu sinal válido de velocidade das rodas/câmbio.",
            relatedSystem = "Transmissão e velocímetro",
            vehicleCheckAdvice = "Verificar sensor de velocidade no câmbio ou sinal do ABS.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0505" to DtcTemplate(
            title = "Sistema de controle de marcha lenta",
            meaning = "A rotação do motor em marcha lenta não consegue se estabilizar no valor alvo.",
            relatedSystem = "Corpo de borboleta / Atuador de marcha lenta",
            vehicleCheckAdvice = "Verificar limpeza do corpo de borboleta e possíveis entradas de ar.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0560" to DtcTemplate(
            title = "Tensão elétrica do sistema fora da faixa",
            meaning = "A alimentação elétrica da central sofreu queda ou oscilação anormal.",
            relatedSystem = "Bateria, alternador e aterramento",
            vehicleCheckAdvice = "Verificar carga da bateria, alternador e cabos de aterramento.",
            severity = ObdDtcSeverity.ATTENTION
        ),
        "P0638" to DtcTemplate(
            title = "Atuador do corpo de borboleta fora de faixa",
            meaning = "A abertura eletrônica da borboleta não acompanhou o comando solicitado.",
            relatedSystem = "Acelerador eletrônico / TBI",
            vehicleCheckAdvice = "Verificar corpo de borboleta, limpeza e chicote.",
            severity = ObdDtcSeverity.URGENT
        )
    )

    fun explain(code: String, isPending: Boolean = false): ObdDtcInfo {
        val normalized = code.trim().uppercase(Locale.US)
        val exact = KNOWN_CODES[normalized]
        if (exact != null) {
            return ObdDtcInfo(
                code = normalized,
                title = exact.title,
                meaning = exact.meaning,
                relatedSystem = exact.relatedSystem,
                vehicleCheckAdvice = exact.vehicleCheckAdvice,
                severity = exact.severity,
                isPending = isPending
            )
        }

        val systemByFamily = when {
            normalized.startsWith("P01") || normalized.startsWith("P02") ->
                "Medição de ar, combustível e temperatura"
            normalized.startsWith("P03") ->
                "Sistema de ignição e combustão"
            normalized.startsWith("P04") ->
                "Controle de emissões e escapamento"
            normalized.startsWith("P05") ->
                "Velocidade, marcha lenta e alimentação elétrica"
            normalized.startsWith("P06") ->
                "Unidade de controle eletrônico (ECU)"
            normalized.startsWith("P07") || normalized.startsWith("P08") ->
                "Transmissão"
            normalized.startsWith("P1") ->
                "Código específico da montadora (Renault / Powertrain)"
            normalized.startsWith("C") ->
                "Chassi / Freios / ABS"
            normalized.startsWith("B") ->
                "Carroceria / Conforto / Segurança"
            normalized.startsWith("U") ->
                "Comunicação entre módulos (Rede CAN/KWP)"
            else ->
                "Sistema eletrônico do veículo"
        }

        val pendingSuffix = if (isPending) {
            " Código pendente: registrado em teste recente e ainda em confirmação."
        } else {
            ""
        }

        return ObdDtcInfo(
            code = normalized,
            title = "Código de falha $normalized identificado na central",
            meaning = "A central eletrônica registrou um comportamento fora do padrão no grupo técnico correspondente ao código $normalized.$pendingSuffix",
            relatedSystem = systemByFamily,
            vehicleCheckAdvice = if (isPending) {
                "Acompanhar o funcionamento do veículo; se o código permanecer ou a luz da injeção acender, levar à oficina para avaliação."
            } else {
                "Recomenda-se verificar o veículo em oficina mecânica com scanner profissional para inspeção detalhada."
            },
            severity = if (isPending) ObdDtcSeverity.LOW else ObdDtcSeverity.ATTENTION,
            isPending = isPending
        )
    }
}
