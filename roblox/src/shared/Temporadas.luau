--!strict
-- Eventos de temporada según la fecha (hora UTC). Dan un bono de monedas y cambian el ambiente.
export type Temporada = {
	id: string,
	nombre: string,
	emoji: string,
	bono: number, -- multiplicador de monedas
	sombreros: { string }, -- lo que llevan los clientes en la cabeza
	desde: { mes: number, dia: number },
	hasta: { mes: number, dia: number }, -- puede pasar de diciembre a enero
	nieve: boolean?,
	tinte: Color3?,
}

local lista: { Temporada } = {
	{
		id = "navidad",
		nombre = "¡Navidad sobre Ruedas!",
		emoji = "🎄",
		bono = 1.25,
		sombreros = { "🎅", "🎄", "⛄", "🦌", "🎁" },
		desde = { mes = 12, dia = 1 },
		hasta = { mes = 1, dia = 6 },
		nieve = true,
		tinte = Color3.fromRGB(220, 235, 255),
	},
	{
		id = "halloween",
		nombre = "Pasta Terrorífica",
		emoji = "🎃",
		bono = 1.25,
		sombreros = { "🎃", "👻", "🦇", "🧙", "💀" },
		desde = { mes = 10, dia = 20 },
		hasta = { mes = 11, dia = 2 },
		tinte = Color3.fromRGB(255, 200, 150),
	},
}

local porId: { [string]: Temporada } = {}
for _, t in lista do
	porId[t.id] = t
end

local function dentro(t: Temporada, mes: number, dia: number): boolean
	local actual = mes * 100 + dia
	local inicio = t.desde.mes * 100 + t.desde.dia
	local fin = t.hasta.mes * 100 + t.hasta.dia
	if inicio <= fin then
		return actual >= inicio and actual <= fin
	end
	return actual >= inicio or actual <= fin -- cruza el año nuevo
end

-- Temporada activa en un momento dado (segundos Unix), o nil.
local function activa(segundos: number): Temporada?
	local fecha = os.date("!*t", segundos)
	for _, t in lista do
		if dentro(t, fecha.month, fecha.day) then
			return t
		end
	end
	return nil
end

return {
	lista = lista,
	porId = porId,
	activa = activa,
}
