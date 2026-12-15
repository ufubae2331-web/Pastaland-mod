-- Guarda y carga el progreso de cada jugador con DataStoreService.
-- Usa un "bloqueo de sesión" para que entrar en dos servidores a la vez no pierda progreso.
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
local Formato = require(Shared.Formato)

export type Perfil = {
	monedas: number,
	totalGanado: number, -- en toda la historia
	ganadoEsteRenacer: number,
	estrellas: number,
	renacimientos: number,
	platosServidos: number,
	mejorCombo: number,
	diasCompletados: number,
	mejoras: { [string]: number },
	recetas: { [string]: boolean },
	pueblos: { [string]: boolean },
	dificultad: string,
	-- Colección (no se pierde al renacer)
	cosmeticos: { [string]: boolean },
	equipado: { pintura: string, gorro: string },
	mascotas: { [string]: number },
	mascotasEquipadas: { string },
	huevosAbiertos: number,
	logros: { [string]: boolean },
	-- Recompensas
	diario: { ultimoDia: number, racha: number },
	ultimaConexion: number,
	compras: { [string]: boolean },
	misiones: { dia: number, lista: { { id: string, meta: number, progreso: number, reclamada: boolean, salsa: string? } } },
	ajustes: { musica: number, efectos: number, graficosBajos: boolean, temblor: boolean },
	sellos: { [string]: boolean }, -- pueblos con un día de 3 estrellas (la Gran Gira)
	criticosContentos: number,
}

export type Sesion = {
	inicio: number,
	regalos: { [string]: boolean },
	pases: { [string]: boolean },
}

local Datos = {}

local perfiles: { [Player]: Perfil } = {}
local sesiones: { [Player]: Sesion } = {}
local sinGuardar: { [Player]: boolean } = {}
local eventoDatos = Remotos.evento("DatosJugador")
local cargado = Instance.new("BindableEvent")
Datos.Cargado = cargado.Event -- (jugador, perfil, segundosDesconectado)

local BLOQUEO_CADUCA = 300 -- segundos sin renovar para dar un bloqueo por abandonado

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
		mejorCombo = 0,
		diasCompletados = 0,
		mejoras = mejoras,
		recetas = recetasIniciales(),
		pueblos = { [Pueblos.inicial] = true },
		dificultad = "normal",
		cosmeticos = { clasica = true, ninguno = true, chef = true },
		equipado = { pintura = "clasica", gorro = "chef" },
		mascotas = {},
		mascotasEquipadas = {},
		huevosAbiertos = 0,
		logros = {},
		diario = { ultimoDia = 0, racha = 0 },
		ultimaConexion = 0,
		compras = {},
		misiones = { dia = 0, lista = {} },
		ajustes = { musica = 0.6, efectos = 0.8, graficosBajos = false, temblor = true },
		sellos = {},
		criticosContentos = 0,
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
				if #porDefecto > 0 or #valor > 0 then
					(perfil :: any)[clave] = table.clone(valor) -- listas: se toman tal cual
				else
					for k, v in valor do
						(porDefecto :: any)[k] = v
					end
				end
			else
				(perfil :: any)[clave] = valor
			end
		end
	end
	return perfil
end

local function crearLeaderstats(jugador: Player)
	local stats = Instance.new("Folder")
	stats.Name = "leaderstats"
	local monedas = Instance.new("StringValue")
	monedas.Name = "🪙 Monedas"
	monedas.Parent = stats
	local platos = Instance.new("IntValue")
	platos.Name = "🍝 Platos"
	platos.Parent = stats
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
	local m = stats:FindFirstChild("🪙 Monedas") :: StringValue?
	if m then
		m.Value = Formato.numero(perfil.monedas)
	end
	local p = stats:FindFirstChild("🍝 Platos") :: IntValue?
	if p then
		p.Value = perfil.platosServidos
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
		local copia = table.clone(perfil) :: any
		copia.sesion = sesiones[jugador]
		copia.ahora = os.time()
		eventoDatos:FireClient(jugador, copia)
	end
end

-- Lee el perfil y toma el bloqueo. Devuelve (ok, datosGuardados).
local function leerConBloqueo(jugador: Player): (boolean, any)
	local clave = "j_" .. jugador.UserId
	for intento = 1, 8 do
		local bloqueado = false
		local leido = nil
		local ok, err = pcall(function()
			(almacen :: DataStore):UpdateAsync(clave, function(viejo)
				if
					intento < 6 -- tras varios intentos se toma igualmente (el otro servidor pudo caerse)
					and type(viejo) == "table"
					and type(viejo.bloqueo) == "table"
					and viejo.bloqueo.servidor ~= game.JobId
					and os.time() - (viejo.bloqueo.hora or 0) < BLOQUEO_CADUCA
				then
					bloqueado = true
					return nil -- no escribe nada
				end
				local nuevo = if type(viejo) == "table" then viejo else {}
				nuevo.bloqueo = { servidor = game.JobId, hora = os.time() }
				leido = nuevo
				return nuevo
			end)
		end)
		if ok and not bloqueado then
			return true, leido
		end
		if not ok then
			warn(`[Datos] Error al cargar a {jugador.Name} (intento {intento}):`, err)
		end
		if not jugador.Parent then
			return false, nil
		end
		task.wait(if bloqueado then 5 else 2)
	end
	return false, nil
end

function Datos.cargar(jugador: Player)
	local guardado = nil
	local exito = false
	if almacen then
		exito, guardado = leerConBloqueo(jugador)
	end
	if not exito then
		-- Si no se pudo leer, no guardamos para no pisar un progreso que sí existe.
		sinGuardar[jugador] = true
	end
	if not jugador.Parent then
		return
	end
	local perfil = reconciliar(guardado)
	local desconectado = if perfil.ultimaConexion > 0 then os.time() - perfil.ultimaConexion else 0
	perfiles[jugador] = perfil
	sesiones[jugador] = { inicio = os.time(), regalos = {}, pases = {} }
	crearLeaderstats(jugador)
	cargado:Fire(jugador, perfil, desconectado)
	Datos.enviar(jugador)
	-- La pantalla de carga del cliente espera a esto.
	jugador:SetAttribute("DatosListos", true)
end

function Datos.guardar(jugador: Player, soltar: boolean?)
	local perfil = perfiles[jugador]
	if not perfil or not almacen or sinGuardar[jugador] then
		return
	end
	perfil.ultimaConexion = os.time()
	local ok, err = pcall(function()
		(almacen :: DataStore):UpdateAsync("j_" .. jugador.UserId, function(viejo)
			if
				type(viejo) == "table"
				and type(viejo.bloqueo) == "table"
				and viejo.bloqueo.servidor ~= game.JobId
				and os.time() - (viejo.bloqueo.hora or 0) < BLOQUEO_CADUCA
			then
				return nil -- otro servidor tiene el perfil: no lo pisamos
			end
			local datos = table.clone(perfil) :: any
			datos.bloqueo = if soltar then nil else { servidor = game.JobId, hora = os.time() }
			return datos
		end)
	end)
	if not ok then
		warn(`[Datos] No se pudo guardar a {jugador.Name}:`, err)
	end
end

function Datos.obtener(jugador: Player): Perfil?
	return perfiles[jugador]
end

function Datos.sesion(jugador: Player): Sesion?
	return sesiones[jugador]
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

-- Multiplicador del mejor pueblo desbloqueado: sirve para que los premios fijos crezcan con el juego.
function Datos.multiplicadorPueblo(perfil: Perfil): number
	local mejor = 1
	for _, p in Pueblos.lista do
		if perfil.pueblos[p.id] then
			mejor = math.max(mejor, p.multiplicador)
		end
	end
	return mejor
end

function Datos.iniciar()
	Players.PlayerAdded:Connect(Datos.cargar)
	for _, j in Players:GetPlayers() do
		task.spawn(Datos.cargar, j)
	end
	Players.PlayerRemoving:Connect(function(jugador)
		Datos.guardar(jugador, true)
		perfiles[jugador] = nil
		sesiones[jugador] = nil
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
				Datos.guardar(jugador, true)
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
