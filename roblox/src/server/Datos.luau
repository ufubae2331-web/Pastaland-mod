-- Guarda y carga el progreso de cada jugador con DataStoreService.
-- En Studio sin acceso a la API se juega con datos nuevos y no se guarda nada.
local DataStoreService = game:GetService("DataStoreService")
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Remotos = require(Shared.Remotos)
local Recetas = require(Shared.Recetas)
local Mejoras = require(Shared.Mejoras)
local Pueblos = require(Shared.Pueblos)

export type Perfil = {
	monedas: number,
	totalGanado: number, -- en toda la historia
	ganadoEsteRenacer: number,
	estrellas: number,
	renacimientos: number,
	platosServidos: number,
	mejoras: { [string]: number },
	recetas: { [string]: boolean },
	pueblos: { [string]: boolean },
	dificultad: string,
}

local Datos = {}

local perfiles: { [Player]: Perfil } = {}
local sinGuardar: { [Player]: boolean } = {}
local eventoDatos = Remotos.evento("DatosJugador")

local almacen: DataStore? = nil
do
	local ok, resultado = pcall(function()
		return DataStoreService:GetDataStore(Config.DATASTORE)
	end)
	if ok then
		almacen = resultado
	else
		warn("[Datos] DataStore no disponible, no se guardará el progreso:", resultado)
	end
end

local function recetasIniciales(): { [string]: boolean }
	local r = {}
	for _, p in Recetas.pastas do
		if p.coste == 0 then
			r[p.id] = true
		end
	end
	for _, s in Recetas.salsas do
		if s.coste == 0 then
			r[s.id] = true
		end
	end
	return r
end

local function plantilla(): Perfil
	local mejoras = {}
	for _, m in Mejoras.lista do
		mejoras[m.id] = 0
	end
	return {
		monedas = 0,
		totalGanado = 0,
		ganadoEsteRenacer = 0,
		estrellas = 0,
		renacimientos = 0,
		platosServidos = 0,
		mejoras = mejoras,
		recetas = recetasIniciales(),
		pueblos = { [Pueblos.inicial] = true },
		dificultad = "normal",
	}
end
Datos.plantilla = plantilla
Datos.recetasIniciales = recetasIniciales

-- Completa con valores por defecto lo que falte en un perfil viejo.
local function reconciliar(guardado: any): Perfil
	local perfil = plantilla()
	if type(guardado) ~= "table" then
		return perfil
	end
	for clave, valor in guardado do
		local porDefecto = (perfil :: any)[clave]
		if porDefecto ~= nil and type(porDefecto) == type(valor) then
			if type(valor) == "table" then
				for k, v in valor do
					(porDefecto :: any)[k] = v
				end
			else
				(perfil :: any)[clave] = valor
			end
		end
	end
	return perfil
end

local function crearLeaderstats(jugador: Player, perfil: Perfil)
	local stats = Instance.new("Folder")
	stats.Name = "leaderstats"
	local monedas = Instance.new("StringValue")
	monedas.Name = "🪙 Monedas"
	monedas.Parent = stats
	local estrellas = Instance.new("IntValue")
	estrellas.Name = "⭐ Estrellas"
	estrellas.Parent = stats
	stats.Parent = jugador
end

local function actualizarLeaderstats(jugador: Player, perfil: Perfil)
	local stats = jugador:FindFirstChild("leaderstats")
	if not stats then
		return
	end
	local Formato = require(Shared.Formato)
	local m = stats:FindFirstChild("🪙 Monedas") :: StringValue?
	if m then
		m.Value = Formato.numero(perfil.monedas)
	end
	local e = stats:FindFirstChild("⭐ Estrellas") :: IntValue?
	if e then
		e.Value = perfil.estrellas
	end
end

function Datos.enviar(jugador: Player)
	local perfil = perfiles[jugador]
	if perfil then
		actualizarLeaderstats(jugador, perfil)
		eventoDatos:FireClient(jugador, perfil)
	end
end

function Datos.cargar(jugador: Player)
	local guardado = nil
	local exito = false
	if almacen then
		for intento = 1, 3 do
			local ok, resultado = pcall(function()
				return (almacen :: DataStore):GetAsync("j_" .. jugador.UserId)
			end)
			if ok then
				guardado = resultado
				exito = true
				break
			end
			warn(`[Datos] Error al cargar a {jugador.Name} (intento {intento}):`, resultado)
			task.wait(1.5)
		end
	end
	if not exito then
		-- Si no se pudo leer, no guardamos para no pisar un progreso que sí existe.
		sinGuardar[jugador] = true
	end
	if not jugador.Parent then
		return
	end
	local perfil = reconciliar(guardado)
	perfiles[jugador] = perfil
	crearLeaderstats(jugador, perfil)
	Datos.enviar(jugador)
end

function Datos.guardar(jugador: Player)
	local perfil = perfiles[jugador]
	if not perfil or not almacen or sinGuardar[jugador] then
		return
	end
	local ok, err = pcall(function()
		(almacen :: DataStore):UpdateAsync("j_" .. jugador.UserId, function()
			return perfil
		end)
	end)
	if not ok then
		warn(`[Datos] No se pudo guardar a {jugador.Name}:`, err)
	end
end

function Datos.obtener(jugador: Player): Perfil?
	return perfiles[jugador]
end

function Datos.sumarMonedas(jugador: Player, cantidad: number)
	local perfil = perfiles[jugador]
	if not perfil or cantidad <= 0 then
		return
	end
	cantidad = math.floor(cantidad)
	perfil.monedas += cantidad
	perfil.totalGanado += cantidad
	perfil.ganadoEsteRenacer += cantidad
	Datos.enviar(jugador)
end

function Datos.gastar(jugador: Player, cantidad: number): boolean
	local perfil = perfiles[jugador]
	if not perfil or perfil.monedas < cantidad then
		return false
	end
	perfil.monedas -= cantidad
	return true
end

function Datos.iniciar()
	Players.PlayerAdded:Connect(Datos.cargar)
	for _, j in Players:GetPlayers() do
		task.spawn(Datos.cargar, j)
	end
	Players.PlayerRemoving:Connect(function(jugador)
		Datos.guardar(jugador)
		perfiles[jugador] = nil
		sinGuardar[jugador] = nil
	end)
	task.spawn(function()
		while true do
			task.wait(Config.AUTOGUARDADO)
			for jugador in perfiles do
				task.spawn(Datos.guardar, jugador)
			end
		end
	end)
	game:BindToClose(function()
		local pendientes = 0
		for jugador in perfiles do
			pendientes += 1
			task.spawn(function()
				Datos.guardar(jugador)
				pendientes -= 1
			end)
		end
		local limite = os.clock() + 25
		while pendientes > 0 and os.clock() < limite do
			task.wait(0.2)
		end
	end)
end

return Datos
