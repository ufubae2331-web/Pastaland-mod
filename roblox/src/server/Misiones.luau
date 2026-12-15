-- Misiones diarias: se generan al empezar el día y avanzan con lo que pasa en la partida.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Misiones = require(Shared.Misiones)
local Recompensas = require(Shared.Recompensas)
local Recetas = require(Shared.Recetas)
local Remotos = require(Shared.Remotos)
local Tema = require(Shared.Tema)
local Formato = require(Shared.Formato)
local Datos = require(script.Parent.Datos)

local eventoEfecto = Remotos.evento("Efecto")

local Servicio = {}

-- Crea las misiones de hoy si aún no existen.
function Servicio.asegurar(jugador: Player): boolean
	local perfil = Datos.obtener(jugador)
	if not perfil then
		return false
	end
	local hoy = Recompensas.dia(os.time())
	if perfil.misiones.dia == hoy and #perfil.misiones.lista > 0 then
		return false
	end
	local rng = Random.new(hoy * 7919 + jugador.UserId % 100000)
	local disponibles = table.clone(Misiones.lista)
	local lista = {}
	for _ = 1, Misiones.POR_DIA do
		local definicion = table.remove(disponibles, rng:NextInteger(1, #disponibles))
		local mision = {
			id = definicion.id,
			meta = rng:NextInteger(definicion.minimo, definicion.maximo),
			progreso = 0,
			reclamada = false,
			salsa = nil :: string?,
		}
		if definicion.id == "salsa" then
			local salsas = {}
			for _, s in Recetas.salsas do
				if perfil.recetas[s.id] then
					table.insert(salsas, s.id)
				end
			end
			mision.salsa = salsas[rng:NextInteger(1, #salsas)]
		end
		table.insert(lista, mision)
	end
	perfil.misiones = { dia = hoy, lista = lista }
	return true
end

-- Suma progreso. "detalle" es la salsa en las misiones de salsa.
function Servicio.sumar(jugador: Player, id: string, cantidad: number, detalle: string?)
	local perfil = Datos.obtener(jugador)
	if not perfil then
		return
	end
	Servicio.asegurar(jugador)
	local cambio = false
	for _, m in perfil.misiones.lista do
		if m.id == id and not m.reclamada and m.progreso < m.meta and (m.salsa == nil or m.salsa == detalle) then
			local definicion = Misiones.porId[m.id]
			local antes = m.progreso
			if definicion.esMaximo then
				m.progreso = math.max(m.progreso, cantidad)
			else
				m.progreso += cantidad
			end
			m.progreso = math.min(m.progreso, m.meta)
			cambio = cambio or m.progreso ~= antes
			if antes < m.meta and m.progreso >= m.meta then
				eventoEfecto:FireClient(jugador, {
					tipo = "logro",
					texto = "📋 ¡Misión cumplida! Reclama tu premio en «Misiones»",
					color = Tema.Colores.Verde,
				})
			end
		end
	end
	-- Amasar llega muy seguido: no se reenvía el perfil en cada toque.
	if cambio and id ~= "amasar" then
		Datos.enviar(jugador)
	end
end

function Servicio.premio(perfil: Datos.Perfil, id: string): number
	local definicion = Misiones.porId[id]
	return math.floor(definicion.premio * Datos.multiplicadorPueblo(perfil))
end

function Servicio.reclamar(jugador: Player, indice: number): (boolean, string)
	local perfil = Datos.obtener(jugador)
	if not perfil then
		return false, "⏳ Cargando..."
	end
	Servicio.asegurar(jugador)
	local m = perfil.misiones.lista[indice]
	if not m then
		return false, "Misión no válida"
	end
	if m.reclamada then
		return false, "Ya reclamaste esta misión"
	end
	if m.progreso < m.meta then
		return false, "Aún no la has terminado"
	end
	m.reclamada = true
	local premio = Servicio.premio(perfil, m.id)
	Datos.sumarMonedas(jugador, premio)
	return true, `📋 ¡Premio de misión! +🪙 {Formato.numero(premio)}`
end

function Servicio.iniciar()
	Datos.Cargado:Connect(function(jugador)
		Servicio.asegurar(jugador)
	end)
	-- A medianoche aparecen misiones nuevas para quien siga jugando.
	task.spawn(function()
		while true do
			task.wait(60)
			for _, jugador in game:GetService("Players"):GetPlayers() do
				if Servicio.asegurar(jugador) then
					Datos.enviar(jugador)
				end
			end
		end
	end)
	Remotos.evento("Ajustes").OnServerEvent:Connect(function(jugador, ajustes)
		local perfil = Datos.obtener(jugador)
		if not perfil or type(ajustes) ~= "table" then
			return
		end
		if type(ajustes.musica) == "number" then
			perfil.ajustes.musica = math.clamp(ajustes.musica, 0, 1)
		end
		if type(ajustes.efectos) == "number" then
			perfil.ajustes.efectos = math.clamp(ajustes.efectos, 0, 1)
		end
		if type(ajustes.graficosBajos) == "boolean" then
			perfil.ajustes.graficosBajos = ajustes.graficosBajos
		end
		if type(ajustes.temblor) == "boolean" then
			perfil.ajustes.temblor = ajustes.temblor
		end
	end)
end

return Servicio
