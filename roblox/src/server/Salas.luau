-- Salas del lobby: públicas (cualquiera del servidor) o privadas con código para amigos.
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Remotos = require(Shared.Remotos)
local Dificultades = require(Shared.Dificultades)

local Datos = require(script.Parent.Datos)
local Partida = require(script.Parent.Partida)

type Sala = {
	id: number,
	anfitrion: Player,
	jugadores: { Player },
	listos: { [Player]: boolean },
	dificultad: string,
	privada: boolean,
	codigo: string,
}

local eventoLobby = Remotos.evento("EstadoLobby")
local funcionLobby = Remotos.funcion("AccionLobby")

local salas: { [number]: Sala } = {}
local salaDe: { [Player]: Sala } = {}
local siguienteId = 1

local Salas = {}

local function nuevoCodigo(): string
	while true do
		local codigo = tostring(math.random(1000, 9999))
		local usado = false
		for _, s in salas do
			if s.codigo == codigo then
				usado = true
			end
		end
		if not usado then
			return codigo
		end
	end
end

local function estadoPara(j: Player)
	local lista = {}
	for _, s in salas do
		if not s.privada then
			table.insert(lista, {
				id = s.id,
				anfitrion = s.anfitrion.DisplayName,
				jugadores = #s.jugadores,
				max = Config.MAX_JUGADORES_SALA,
				dificultad = s.dificultad,
			})
		end
	end
	table.sort(lista, function(a, b)
		return a.id < b.id
	end)
	local mia = nil
	local s = salaDe[j]
	if s then
		local miembros = {}
		for _, m in s.jugadores do
			table.insert(miembros, {
				nombre = m.DisplayName,
				userId = m.UserId,
				listo = s.listos[m] == true or m == s.anfitrion,
				anfitrion = m == s.anfitrion,
			})
		end
		mia = {
			id = s.id,
			codigo = s.codigo,
			privada = s.privada,
			dificultad = s.dificultad,
			esAnfitrion = s.anfitrion == j,
			miembros = miembros,
			max = Config.MAX_JUGADORES_SALA,
		}
	end
	return { salas = lista, mia = mia }
end

function Salas.enviar(j: Player)
	if not Partida.de(j) then
		eventoLobby:FireClient(j, estadoPara(j))
	end
end

function Salas.enviarTodos()
	for _, j in Players:GetPlayers() do
		Salas.enviar(j)
	end
end

local function salir(j: Player)
	local s = salaDe[j]
	if not s then
		return
	end
	salaDe[j] = nil
	s.listos[j] = nil
	local i = table.find(s.jugadores, j)
	if i then
		table.remove(s.jugadores, i)
	end
	if #s.jugadores == 0 then
		salas[s.id] = nil
	elseif s.anfitrion == j then
		s.anfitrion = s.jugadores[1]
	end
end

local function crear(j: Player, privada: boolean, dificultad: string): Sala
	salir(j)
	local s: Sala = {
		id = siguienteId,
		anfitrion = j,
		jugadores = { j },
		listos = {},
		dificultad = if Dificultades.porId[dificultad] then dificultad else Dificultades.porDefecto,
		privada = privada,
		codigo = nuevoCodigo(),
	}
	siguienteId += 1
	salas[s.id] = s
	salaDe[j] = s
	return s
end

local function unirse(j: Player, s: Sala): (boolean, string)
	if salaDe[j] == s then
		return true, "Ya estás en esta sala"
	end
	if #s.jugadores >= Config.MAX_JUGADORES_SALA then
		return false, "😅 La sala está llena"
	end
	salir(j)
	table.insert(s.jugadores, j)
	salaDe[j] = s
	return true, `🎉 ¡Te uniste a la sala de {s.anfitrion.DisplayName}!`
end

local function empezar(s: Sala)
	salas[s.id] = nil
	for _, m in s.jugadores do
		salaDe[m] = nil
	end
	Partida.nueva(s.jugadores, s.dificultad)
end

local function accion(j: Player, nombre: any, datos: any): (boolean, string)
	if Partida.de(j) then
		return false, "Ya estás en una partida"
	end
	if not Datos.obtener(j) then
		return false, "⏳ Cargando tus datos..."
	end
	datos = if type(datos) == "table" then datos else {}
	local s = salaDe[j]

	if nombre == "crear" then
		crear(j, datos.privada == true, tostring(datos.dificultad))
		return true, if datos.privada then "🔒 Sala privada creada: comparte el código" else "🎉 ¡Sala creada!"
	elseif nombre == "solo" then
		local sala = crear(j, true, tostring(datos.dificultad))
		empezar(sala)
		return true, "🚐 ¡Buen viaje!"
	elseif nombre == "unirse" then
		local destino = salas[tonumber(datos.id) or -1]
		if not destino or destino.privada then
			return false, "Esa sala ya no existe"
		end
		return unirse(j, destino)
	elseif nombre == "codigo" then
		local codigo = tostring(datos.codigo or "")
		for _, sala in salas do
			if sala.codigo == codigo then
				return unirse(j, sala)
			end
		end
		return false, "❌ No hay ninguna sala con ese código"
	elseif nombre == "salir" then
		salir(j)
		return true, "Saliste de la sala"
	elseif nombre == "listo" then
		if not s then
			return false, "No estás en una sala"
		end
		s.listos[j] = not s.listos[j]
		return true, if s.listos[j] then "✅ ¡Listo!" else "Ya no estás listo"
	elseif nombre == "dificultad" then
		local id = tostring(datos.dificultad)
		if not Dificultades.porId[id] then
			return false, "Dificultad desconocida"
		end
		local perfil = Datos.obtener(j)
		if perfil then
			perfil.dificultad = id
			Datos.enviar(j)
		end
		if s then
			if s.anfitrion ~= j then
				return false, "Solo el anfitrión cambia la dificultad"
			end
			s.dificultad = id
		end
		return true, Dificultades.porId[id].emoji .. " " .. Dificultades.porId[id].nombre
	elseif nombre == "empezar" then
		if not s or s.anfitrion ~= j then
			return false, "Solo el anfitrión puede empezar"
		end
		for _, m in s.jugadores do
			if m ~= s.anfitrion and not s.listos[m] then
				return false, `⏳ Falta que {m.DisplayName} esté listo`
			end
		end
		empezar(s)
		return true, "🚐 ¡Buen viaje!"
	end
	return false, "Acción desconocida"
end

function Salas.iniciar()
	funcionLobby.OnServerInvoke = function(j, nombre, datos)
		local ok, mensaje = accion(j, nombre, datos)
		Salas.enviarTodos()
		return ok, mensaje
	end
	Partida.alVolverAlLobby = function()
		Salas.enviarTodos()
	end
	Players.PlayerAdded:Connect(function(j)
		task.wait(1)
		Salas.enviar(j)
	end)
	Players.PlayerRemoving:Connect(function(j)
		salir(j)
		task.defer(Salas.enviarTodos)
	end)
end

return Salas
