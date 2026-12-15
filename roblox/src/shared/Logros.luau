--!strict
-- Logros con premio en monedas. Si pones un ID de insignia (Badge) también se entrega en Roblox.
export type Logro = {
	id: string,
	nombre: string,
	emoji: string,
	descripcion: string,
	premio: number,
	insignia: number, -- ID de la insignia de Roblox; 0 = sin insignia
	cumple: (perfil: any) -> boolean,
}

local function pueblos(perfil: any): number
	local n = 0
	for _, tiene in perfil.pueblos do
		if tiene then
			n += 1
		end
	end
	return n
end

local function mascotas(perfil: any): number
	local n = 0
	for _, cantidad in perfil.mascotas do
		n += cantidad
	end
	return n
end

local lista: { Logro } = {
	{ id = "primerPlato", nombre = "¡Primer plato!", emoji = "🍝", descripcion = "Sirve tu primer plato", premio = 50, insignia = 0,
		cumple = function(p) return p.platosServidos >= 1 end },
	{ id = "platos100", nombre = "Cocinero Pro", emoji = "👨‍🍳", descripcion = "Sirve 100 platos", premio = 1500, insignia = 0,
		cumple = function(p) return p.platosServidos >= 100 end },
	{ id = "platos1000", nombre = "Leyenda de la Pasta", emoji = "🏆", descripcion = "Sirve 1000 platos", premio = 40000, insignia = 0,
		cumple = function(p) return p.platosServidos >= 1000 end },
	{ id = "combo10", nombre = "¡Imparable!", emoji = "🔥", descripcion = "Consigue un combo x10", premio = 2000, insignia = 0,
		cumple = function(p) return p.mejorCombo >= 10 end },
	{ id = "dias10", nombre = "Viajero", emoji = "🚐", descripcion = "Completa 10 días de servicio", premio = 3000, insignia = 0,
		cumple = function(p) return p.diasCompletados >= 10 end },
	{ id = "pueblos3", nombre = "Trotamundos", emoji = "🗺️", descripcion = "Desbloquea 3 pueblos", premio = 10000, insignia = 0,
		cumple = function(p) return pueblos(p) >= 3 end },
	{ id = "volcan", nombre = "¡Qué calor!", emoji = "🌋", descripcion = "Desbloquea el Volcán Picante", premio = 1000000, insignia = 0,
		cumple = function(p) return p.pueblos.volcan == true end },
	{ id = "millonario", nombre = "Millonario", emoji = "💰", descripcion = "Gana 1M monedas en total", premio = 50000, insignia = 0,
		cumple = function(p) return p.totalGanado >= 1000000 end },
	{ id = "mascota", nombre = "Mi primera mascota", emoji = "🥚", descripcion = "Abre un huevo", premio = 200, insignia = 0,
		cumple = function(p) return mascotas(p) >= 1 end },
	{ id = "renacer", nombre = "Estrella Naciente", emoji = "⭐", descripcion = "Renace por primera vez", premio = 5000, insignia = 0,
		cumple = function(p) return p.renacimientos >= 1 end },
	{ id = "granGira", nombre = "¡La Gran Gira!", emoji = "🗺️", descripcion = "Consigue el sello ⭐⭐⭐ de los 6 pueblos", premio = 5000000, insignia = 0,
		cumple = function(p)
			local n = 0
			for _, tiene in p.sellos do
				if tiene then
					n += 1
				end
			end
			return n >= 6
		end },
	{ id = "critico", nombre = "Reseña de 5 estrellas", emoji = "🧐", descripcion = "Contenta al crítico gastronómico", premio = 3000, insignia = 0,
		cumple = function(p) return p.criticosContentos >= 1 end },
	{ id = "racha7", nombre = "Fiel a la Pasta", emoji = "📅", descripcion = "Racha diaria de 7 días", premio = 8000, insignia = 0,
		cumple = function(p) return p.diario.racha >= 7 end },
}

local porId: { [string]: Logro } = {}
for _, l in lista do
	porId[l.id] = l
end

return {
	lista = lista,
	porId = porId,
}
