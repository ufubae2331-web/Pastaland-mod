--!strict
-- Números grandes en formato corto: 1.2K, 3.45M...
local SUFIJOS = { "", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc" }

local Formato = {}

function Formato.numero(n: number): string
	if n ~= n then
		return "0"
	end
	local signo = if n < 0 then "-" else ""
	n = math.abs(n)
	if n < 1000 then
		return signo .. tostring(math.floor(n))
	end
	local indice = 1
	while n >= 1000 and indice < #SUFIJOS do
		n /= 1000
		indice += 1
	end
	local texto: string
	if n >= 100 then
		texto = string.format("%d", math.floor(n))
	elseif n >= 10 then
		texto = string.format("%.1f", math.floor(n * 10) / 10)
	else
		texto = string.format("%.2f", math.floor(n * 100) / 100)
	end
	if string.find(texto, ".", 1, true) then
		-- Solo se quitan ceros decimales: "1.20" → "1.2", "3.00" → "3" (pero "100" se queda igual).
		texto = texto:gsub("0+$", ""):gsub("%.$", "")
	end
	return signo .. texto .. SUFIJOS[indice]
end

function Formato.tiempo(segundos: number): string
	segundos = math.max(0, math.ceil(segundos))
	return string.format("%d:%02d", segundos // 60, segundos % 60)
end

return Formato
