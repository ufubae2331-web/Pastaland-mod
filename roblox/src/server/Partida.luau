-- Una partida: el grupo viaja en la autocaravana, monta el puesto, cocina y sirve.
-- Fases: "viaje" → "montaje" → "servicio" → "resumen" → (otro viaje o vuelta al lobby)
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")
local TweenService = game:GetService("TweenService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Tema = require(Shared.Tema)
local Remotos = require(Shared.Remotos)
local Recetas = require(Shared.Recetas)
local Mejoras = require(Shared.Mejoras)
local Pueblos = require(Shared.Pueblos)
local Dificultades = require(Shared.Dificultades)
local Formato = require(Shared.Formato)
local Temporadas = require(Shared.Temporadas)

local Datos = require(script.Parent.Datos)
local Economia = require(script.Parent.Economia)
local Monetizacion = require(script.Parent.Monetizacion)
local Insignias = require(script.Parent.Insignias)
local Misiones = require(script.Parent.Misiones)
local Clientes = require(script.Parent.Clientes)
local Analitica = require(script.Parent.Analitica)
local Piezas = require(script.Parent.Mundo.Piezas)
local Autocaravana = require(script.Parent.Mundo.Autocaravana)
local Tramo = require(script.Parent.Mundo.Tramo)
local Lobby = require(script.Parent.Mundo.Lobby)

local eventoEstado = Remotos.evento("EstadoPartida")
local eventoEfecto = Remotos.evento("Efecto")
local eventoConducir = Remotos.evento("Conducir")
local eventoAmasar = Remotos.evento("Amasar")
local funcionAccion = Remotos.funcion("AccionPartida")

local TAREAS = {
	{ id = "ventanilla", nombre = "Abrir la ventanilla", emoji = "🪟" },
	{ id = "toldo", nombre = "Desplegar el toldo", emoji = "⛱️" },
	{ id = "mesas", nombre = "Sacar las mesas", emoji = "🪑" },
	{ id = "fogones", nombre = "Encender los fogones", emoji = "🔥" },
	{ id = "cartel", nombre = "Poner el cartel de ABIERTO", emoji = "🪧" },
}
local CARRILES = { -13, 0, 13 }

type Plato = { pasta: string, estado: string, salsa: string?, extra: string? }
type EnOlla = { pasta: string, inicio: number }

local Partida = {}
Partida.__index = Partida

local partidas: { [number]: any } = {}
local partidaDe: { [Player]: any } = {}

-- Lo asigna Salas para refrescar el lobby cuando alguien vuelve.
Partida.alVolverAlLobby = nil :: ((Player) -> ())?

local function ahora(): number
	return workspace:GetServerTimeNow()
end

local function humanoide(j: Player): Humanoid?
	local personaje = j.Character
	return if personaje then personaje:FindFirstChildOfClass("Humanoid") else nil
end

local function permitirSalto(j: Player, permitir: boolean)
	local h = humanoide(j)
	if h then
		h.JumpHeight = if permitir then 7.2 else 0
		h.JumpPower = if permitir then 50 else 0
	end
end

local function levantar(j: Player)
	local h = humanoide(j)
	if h and h.SeatPart then
		local soldadura = h.SeatPart:FindFirstChild("SeatWeld")
		if soldadura then
			soldadura:Destroy()
		end
		h.Sit = false
	end
end

-- ===== Protección contra trampas =====
-- El servidor comprueba que quien usa algo está de verdad cerca (no se fía del cliente).
local function posicionDe(objeto: Instance): (Vector3?, number)
	if objeto:IsA("BasePart") then
		return objeto.Position, objeto.Size.Magnitude / 2
	elseif objeto:IsA("Attachment") then
		return objeto.WorldPosition, 0
	end
	return nil, 0
end

local function cerca(j: Player, objeto: Instance, maximo: number): boolean
	local personaje = j.Character
	local raiz = if personaje then personaje:FindFirstChild("HumanoidRootPart") :: BasePart? else nil
	local posicion, radio = posicionDe(objeto)
	if not raiz or not posicion then
		return false
	end
	return (raiz.Position - posicion).Magnitude <= maximo + radio
end

function Partida.de(j: Player): any
	return partidaDe[j]
end

function Partida.nueva(jugadores: { Player }, dificultadId: string)
	local slot = 1
	while partidas[slot] do
		slot += 1
	end
	local self = setmetatable({}, Partida)
	self.slot = slot
	self.origen = Config.ORIGEN_PARTIDAS + Vector3.new(slot * Config.ESPACIO_PARTIDAS, 0, 0)
	self.jugadores = table.clone(jugadores)
	self.anfitrion = jugadores[1]
	self.dificultad = Dificultades.porId[dificultadId] or Dificultades.porId[Dificultades.porDefecto]
	self.rng = Random.new()
	self.carpeta = Instance.new("Folder")
	self.carpeta.Name = "Partida_" .. slot
	self.carpeta.Parent = workspace
	self.auto = Autocaravana.construir(self.carpeta)
	self.extras = nil :: Folder?
	self.tramo = nil :: Tramo.Tramo?
	self.zInicioTramo = 0
	self.z, self.x, self.giro, self.velocidad, self.aturdido, self.turbo = 0, 0, 0, 0, 0, 0
	self.horaPunta = nil :: { inicio: number, fin: number, avisada: boolean }?
	self.puebloId = Pueblos.inicial
	self.fase = "viaje"
	self.masa = 0
	self.ganado = {} :: { [Player]: number }
	self.mano = {} :: { [Player]: Plato }
	self.olla = {} :: { EnOlla }
	self.clientes = {} :: { Clientes.Cliente }
	self.puestos = {} :: { [number]: boolean }
	self.entradas = {} :: { [Player]: { s: number, t: number } }
	self.ultimoAmasar = {} :: { [Player]: number }
	self.ultimaAccion = {} :: { [Player]: number }
	self.soportesTarea = {} :: { [string]: Instance }
	self.proxCritico = math.huge
	self.criticoContento = false
	self.sellosNuevos = {} :: { [Player]: boolean }
	self.tareas = {} :: { [string]: boolean }
	self.recetas = {} :: { [string]: boolean }
	self.combo, self.mejorCombo, self.servidos, self.enfadados = 0, 0, 0, 0
	self.fin = 0
	self.proxCliente, self.proxAyudante, self.proxRevision, self.proxEnvio = 0, 0, 0, 0
	self.resumen = nil
	self.sucio = true
	partidas[slot] = self
	for _, j in self.jugadores do
		partidaDe[j] = self
		self.ganado[j] = 0
		Analitica.paso(j, "partida")
		Analitica.evento(j, "Dificultad_" .. self.dificultad.id)
	end
	self.amigos = {} :: { [Player]: number }
	self:crearAvisos()
	self:iniciarViaje(Pueblos.inicial)
	task.spawn(self.calcularAmigos, self)
	return self
end

-- Bono de amigos: +10 % por cada amigo de Roblox en el grupo (máximo +30 %).
function Partida:calcularAmigos()
	local alguno = false
	for _, j in table.clone(self.jugadores) do
		local n = 0
		for _, otro in self.jugadores do
			if otro ~= j then
				local ok, son = pcall(function()
					return j:IsFriendsWith(otro.UserId)
				end)
				if ok and son then
					n += 1
				end
			end
		end
		self.amigos[j] = n
		alguno = alguno or n > 0
	end
	if alguno and partidas[self.slot] == self then
		self:aviso("🤝 ¡Bono de amigos! Jugar con tus amigos da más monedas", Tema.Colores.Verde)
		self.sucio = true
	end
end

function Partida:bonoAmigos(j: Player): number
	return 1 + 0.1 * math.min(self.amigos[j] or 0, 3)
end

-- ===== Utilidades =====

-- Bono de los eventos de temporada (Navidad, Halloween...).
function Partida:bonoTemporada(): number
	local temporada = Temporadas.activa(os.time())
	return if temporada then temporada.bono else 1
end

function Partida:mundo(local_: CFrame): CFrame
	return self.auto.modelo:GetPivot() * local_
end

-- Para las mejoras del vehículo se usa el mejor nivel del grupo.
function Partida:mejorNivel(id: string): number
	local mejor = 0
	for _, j in self.jugadores do
		mejor = math.max(mejor, Economia.nivel(Datos.obtener(j), id))
	end
	return mejor
end

function Partida:efecto(datos: { [string]: any }, solo: Player?)
	if solo then
		eventoEfecto:FireClient(solo, datos)
		return
	end
	for _, j in self.jugadores do
		eventoEfecto:FireClient(j, datos)
	end
end

function Partida:aviso(texto: string, color: Color3?)
	self:efecto({ tipo = "aviso", texto = texto, color = color })
end

function Partida:flotante(posicion: Vector3, texto: string, color: Color3?, solo: Player?)
	self:efecto({ tipo = "flotante", posicion = posicion, texto = texto, color = color }, solo)
end

-- Fuera del viaje, el servidor coloca la autocaravana. Durante el viaje solo publica
-- posición y velocidad en atributos y cada cliente la mueve suavemente (ver cliente/Movimiento).
function Partida:colocar(forzar: boolean?)
	local modelo = self.auto.modelo
	if self.fase == "viaje" and not forzar then
		modelo:SetAttribute("MovilX", self.x)
		modelo:SetAttribute("MovilZ", self.z)
		modelo:SetAttribute("MovilGiro", self.giro)
		modelo:SetAttribute("MovilVelocidad", self.velocidad)
		return
	end
	modelo:PivotTo(CFrame.new(self.origen + Vector3.new(self.x, 0.5, self.z)) * CFrame.Angles(0, self.giro, 0))
end

function Partida:movimientoCliente(activo: boolean)
	local modelo = self.auto.modelo
	modelo:SetAttribute("MovilOrigen", self.origen + Vector3.new(0, 0.5, 0))
	modelo:SetAttribute("MovilX", self.x)
	modelo:SetAttribute("MovilZ", self.z)
	modelo:SetAttribute("MovilGiro", self.giro)
	modelo:SetAttribute("MovilVelocidad", 0)
	modelo:SetAttribute("MovilActivo", activo)
end

function Partida:conductor(): Player?
	local h = self.auto.asientoConductor.Occupant
	if h then
		local j = Players:GetPlayerFromCharacter(h.Parent)
		if j and partidaDe[j] == self then
			return j
		end
	end
	return nil
end

function Partida:sentar(j: Player, asiento: Seat): boolean
	local h = humanoide(j)
	local personaje = j.Character
	if not h or not personaje or h.Health <= 0 then
		return false
	end
	if asiento.Occupant and asiento.Occupant ~= h then
		return false
	end
	levantar(j)
	personaje:PivotTo(asiento.CFrame * CFrame.new(0, 3, 0))
	asiento:Sit(h)
	return true
end

function Partida:asientosActivos(activos: boolean)
	self.auto.asientoConductor.Disabled = not activos
	for _, s in self.auto.asientos do
		s.Disabled = not activos
	end
end

function Partida:asientoLibre(): Seat?
	for _, s in self.auto.asientos do
		if not s.Occupant then
			return s
		end
	end
	return nil
end

-- Recetas que conoce al menos un jugador del grupo.
function Partida:calcularRecetas()
	local r = {}
	for _, j in self.jugadores do
		local perfil = Datos.obtener(j)
		if perfil then
			for id, tiene in perfil.recetas do
				if tiene then
					r[id] = true
				end
			end
		end
	end
	local base = Datos.recetasIniciales()
	for id in base do
		r[id] = true
	end
	self.recetas = r
	for id, caja in self.auto.cajas do
		local abierta = r[id] == true
		caja.Transparency = if abierta then 0 else 0.7
		local aviso = caja:FindFirstChildOfClass("ProximityPrompt")
		if aviso then
			aviso.ActionText = if abierta then "Coger" else "🔒 Bloqueada"
		end
	end
	for id, bote in self.auto.salsas do
		bote.Transparency = if r[id] then 0 else 0.7
	end
	for id, cuenco in self.auto.extras do
		cuenco.Transparency = if r[id] then 0 else 0.7
	end
end

function Partida:pueblosDisponibles(): { string }
	local lista = {}
	for _, pueblo in Pueblos.lista do
		for _, j in self.jugadores do
			local perfil = Datos.obtener(j)
			if pueblo.coste == 0 or (perfil and perfil.pueblos[pueblo.id]) then
				table.insert(lista, pueblo.id)
				break
			end
		end
	end
	return lista
end

-- ===== Avisos (ProximityPrompts) =====

function Partida:crearAvisos()
	local auto = self.auto
	self.avisosTarea = {}
	self.avisosCocina = {} :: { ProximityPrompt }

	local function enAdjunto(parte: BasePart, posicion: Vector3): Attachment
		local a = Instance.new("Attachment")
		a.Position = posicion
		a.Parent = parte
		return a
	end
	local chasis = auto.modelo:FindFirstChild("Chasis") :: BasePart
	local soportes = {
		ventanilla = enAdjunto(auto.persiana, Vector3.new(0, -2.5, 0)),
		toldo = enAdjunto(chasis, Vector3.new(9.5, 0, -15)),
		mesas = auto.mesasPila,
		fogones = auto.fogon,
		cartel = enAdjunto(auto.cartel, Vector3.new(0, -3.5, 0)),
	}
	self.soportesTarea = soportes
	for _, tarea in TAREAS do
		local aviso = Piezas.aviso(soportes[tarea.id], tarea.nombre, tarea.emoji .. " Preparar el puesto", 1.2)
		aviso.Enabled = false
		aviso.Triggered:Connect(function(j)
			self:hacerTarea(j, tarea.id)
		end)
		self.avisosTarea[tarea.id] = aviso
	end

	local function cocina(parte: Instance, accion: string, objeto: string, alUsar: (Player) -> ())
		local aviso = Piezas.aviso(parte, accion, objeto, 0)
		aviso.MaxActivationDistance = 7
		aviso.Enabled = false
		aviso.Triggered:Connect(function(j)
			if partidaDe[j] ~= self or self.fase ~= "servicio" then
				return
			end
			-- Nada de usar la cocina desde lejos ni a velocidad imposible.
			local t = os.clock()
			if t - (self.ultimaAccion[j] or 0) < 0.12 then
				return
			end
			if not cerca(j, parte, aviso.MaxActivationDistance + 8) then
				return
			end
			self.ultimaAccion[j] = t
			alUsar(j)
		end)
		table.insert(self.avisosCocina, aviso)
		return aviso
	end
	for id, caja in auto.cajas do
		local pasta = Recetas.pastaPorId[id]
		cocina(caja, "Coger", pasta.emoji .. " " .. pasta.nombre, function(j)
			self:cogerPasta(j, id)
		end)
	end
	cocina(auto.fogon, "Usar la olla", "🍲 Olla", function(j)
		self:usarOlla(j)
	end)
	for id, bote in auto.salsas do
		local salsa = Recetas.salsaPorId[id]
		cocina(bote, "Echar salsa", salsa.emoji .. " " .. salsa.nombre, function(j)
			self:echarSalsa(j, id)
		end)
	end
	for id, cuenco in auto.extras do
		local extra = Recetas.extraPorId[id]
		cocina(cuenco, "Poner extra", extra.emoji .. " " .. extra.nombre, function(j)
			self:ponerExtra(j, id)
		end)
	end
	cocina(auto.basura, "Tirar", "🗑️ Basura", function(j)
		self:tirar(j)
	end)
	local servir = cocina(enAdjunto(auto.mostrador, Vector3.new(-1, 0.5, 0)), "¡Servir!", "🛎️ Ventanilla", function(j)
		self:servir(j)
	end)
	servir.MaxActivationDistance = 9

	self.avisoConducir = Piezas.aviso(auto.asientoConductor, "Conducir", "🚐 Volante", 0)
	self.avisoConducir.MaxActivationDistance = 14
	self.avisoConducir.Triggered:Connect(function(j)
		self:tomarVolante(j)
	end)
end

-- ===== Viaje =====

function Partida:tomarVolante(j: Player): boolean
	if partidaDe[j] == self and self.fase == "viaje" and not self:conductor() then
		if self:sentar(j, self.auto.asientoConductor) then
			self.sucio = true
			self:aviso(`🚐 ¡{j.DisplayName} se pone al volante!`, Tema.Colores.Turquesa)
			return true
		end
	end
	return false
end

function Partida:limpiarPuesto()
	for _, c in self.clientes do
		c.modelo:Destroy()
	end
	self.clientes = {}
	self.puestos = {}
	self.olla = {}
	for _, j in self.jugadores do
		self.mano[j] = nil
		self:mostrarMano(j)
	end
	if self.extras then
		self.extras:Destroy()
		self.extras = nil
	end
	local auto = self.auto
	auto.persiana.CFrame = self:mundo(auto.persianaLocal)
	auto.persiana.Transparency = 0
	auto.persiana.CanCollide = true
	for _, franja in auto.toldo do
		franja.Transparency = 1
	end
	auto.fuego.Enabled = false
	auto.cartelTexto.Text = "CERRADO"
	auto.cartelTexto.BackgroundColor3 = Tema.Colores.Rojo
	auto.mesasPila.Transparency = 0
	for _, aviso in self.avisosCocina do
		aviso.Enabled = false
	end
	for _, aviso in self.avisosTarea do
		aviso.Enabled = false
	end
	auto.ollaTexto.Text = "🍲"
end

function Partida:iniciarViaje(puebloId: string)
	self:limpiarPuesto()
	self.fase = "viaje"
	self.puebloId = puebloId
	self.resumen = nil
	self.tareas = {}
	self.combo, self.mejorCombo, self.servidos, self.enfadados = 0, 0, 0, 0
	for _, j in self.jugadores do
		self.ganado[j] = 0
	end
	if self.tramo then
		self.tramo.carpeta:Destroy()
	end
	self.zInicioTramo = self.z
	self.x, self.giro, self.velocidad, self.aturdido, self.turbo = 0, 0, 0, 0, 0
	self:colocar(true)
	local perfilAnfitrion = Datos.obtener(self.anfitrion)
	Autocaravana.pintar(self.auto, if perfilAnfitrion then perfilAnfitrion.equipado.pintura else "clasica")
	self.auto.escape.Enabled = true
	self:movimientoCliente(true)
	self.tramo = Tramo.construir(self.carpeta, self.origen, self.z, puebloId, self.rng)
	self:calcularRecetas()
	self:asientosActivos(true)

	for i, j in self.jugadores do
		permitirSalto(j, false)
		local asiento = self.auto.asientos[i] or self:asientoLibre()
		if asiento then
			self:sentar(j, asiento)
		end
	end
	local pueblo = Pueblos.porId[puebloId]
	if #self.jugadores == 1 then
		self.auto.letreroPiloto.Text = "🤖 Piloto automático"
		self:aviso(`🚐 ¡Rumbo a {pueblo.nombre} {pueblo.emoji}! El piloto automático conduce: ¡toca AMASAR!`)
	else
		self.auto.letreroPiloto.Text = "🚐 ¡Siéntate aquí para conducir!"
		self:aviso(`🚐 ¡Rumbo a {pueblo.nombre} {pueblo.emoji}! Alguien tiene que ponerse al volante`)
	end
	self.avisoConducir.Enabled = true
	local temporada = Temporadas.activa(os.time())
	if temporada then
		task.delay(3, function()
			if self.fase == "viaje" then
				self:aviso(`{temporada.emoji} ¡Evento {temporada.nombre}! Todo paga +{math.floor((temporada.bono - 1) * 100 + 0.5)} %`, Tema.Colores.Rosa)
			end
		end)
	end
	self.sucio = true
end

function Partida:pilotoAutomatico(): number
	local tramo = self.tramo :: Tramo.Tramo
	local objetivo = 0
	local mejorMoneda = nil
	for _, m in tramo.monedas do
		local d = m.z - self.z
		if m.activo and d > 15 and d < 110 and (not mejorMoneda or m.z < mejorMoneda.z) then
			mejorMoneda = m
		end
	end
	if mejorMoneda then
		objetivo = mejorMoneda.x
	end
	local peligro = nil
	for _, o in tramo.obstaculos do
		local d = o.z - self.z
		if o.activo and d > -12 and d < 85 and (not peligro or o.z < peligro.z) then
			peligro = o
		end
	end
	local t = ahora()
	for _, c in tramo.coches do
		local zc = Tramo.zCoche(c, t)
		local d = zc - self.z
		if c.activo and d > -16 and d < 95 and (not peligro or zc < peligro.z) then
			peligro = { x = c.x, z = zc }
		end
	end
	if peligro and math.abs(peligro.x - objetivo) < 12 then
		local mejor, mejorDistancia = 0, math.huge
		for _, carril in CARRILES do
			if math.abs(carril - peligro.x) >= 12 and math.abs(carril - self.x) < mejorDistancia then
				mejor, mejorDistancia = carril, math.abs(carril - self.x)
			end
		end
		objetivo = mejor
	end
	-- volante +1 = derecha = -X (la autocaravana mira hacia +Z)
	return math.clamp((self.x - objetivo) / 5, -1, 1)
end

function Partida:pasoViaje(dt: number, t: number)
	local tramo = self.tramo :: Tramo.Tramo
	if t >= self.proxRevision then
		self.proxRevision = t + 0.4
		-- Nadie puede bajarse en marcha: si alguien se levanta, vuelve a su asiento.
		for _, j in self.jugadores do
			local h = humanoide(j)
			if h and h.Health > 0 and not h.SeatPart then
				local asiento = self:asientoLibre()
				if asiento then
					self:sentar(j, asiento)
				end
			end
		end
		local hayConductor = self:conductor() ~= nil
		if self.avisoConducir.Enabled == hayConductor then
			self.avisoConducir.Enabled = not hayConductor
			self.sucio = true
		end
	end

	local conductor = self:conductor()
	local volante, acelerador = 0, 0
	local conduce = false
	if conductor then
		local e = self.entradas[conductor]
		if e then
			volante, acelerador = e.s, e.t
		end
		conduce = true
	elseif #self.jugadores == 1 then
		volante = self:pilotoAutomatico()
		conduce = true
	end

	local motor = Mejoras.valor("motor", self:mejorNivel("motor"))
	local objetivo = 0
	if conduce then
		local factor = if acelerador > 0.1 then 1.35 elseif acelerador < -0.1 then 0.45 else 1
		objetivo = Config.VELOCIDAD_BASE * motor * factor
	end
	if self.aturdido > 0 then
		self.aturdido -= dt
		objetivo *= 0.35
	elseif self.turbo > 0 and conduce then
		self.turbo -= dt
		objetivo *= 1.7
	end
	local restante = tramo.parqueZ - self.z
	if restante < 80 then
		-- Llegando al pueblo: se centra y frena solo para aparcar.
		volante = math.clamp(self.x / 4, -1, 1)
		if conduce then
			objetivo = math.max(10, math.min(objetivo, restante * 0.8))
		end
	end
	self.velocidad += (objetivo - self.velocidad) * math.min(1, dt * 1.6)
	local enMarcha = if self.velocidad > 2 then 1 else 0
	local limite = Config.ANCHO_CARRETERA / 2 - 8
	self.x = math.clamp(self.x - volante * 26 * dt * enMarcha, -limite, limite)
	self.z += self.velocidad * dt
	self.giro += (-volante * 0.18 * enMarcha - self.giro) * math.min(1, dt * 6)
	self:colocar()

	for _, o in tramo.obstaculos do
		if o.activo and math.abs(o.z - self.z) < 20 and math.abs(o.x - self.x) < 10 then
			o.activo = false
			self:choque(o)
		end
	end
	for _, m in tramo.monedas do
		if m.activo and math.abs(m.z - self.z) < 20 and math.abs(m.x - self.x) < 10.5 then
			m.activo = false
			self:cogerMoneda(m)
		end
	end
	for _, tb in tramo.turbos do
		if tb.activo and math.abs(tb.z - self.z) < 20 and math.abs(tb.x - self.x) < 10 then
			tb.activo = false
			self.turbo = 2.5
			self:flotante(tb.parte.Position + Vector3.new(0, 8, 0), "⚡ ¡TURBO!", Tema.Colores.Turquesa)
			self:efecto({ tipo = "sonido", nombre = "turbo" })
		end
	end
	for _, c in tramo.coches do
		if c.activo then
			local zc = Tramo.zCoche(c, t)
			if math.abs(zc - self.z) < 24 and math.abs(c.x - self.x) < 11 then
				c.activo = false
				-- Se coloca donde lo ven los clientes y sale volando.
				c.raiz:SetAttribute("MovilVelocidad", nil)
				c.raiz.CFrame = CFrame.new(self.origen + Vector3.new(c.x, 2.5, zc))
				self:choque({ parte = c.raiz, x = c.x, z = zc, activo = false })
			end
		end
	end

	if self.z >= tramo.parqueZ then
		self.z = tramo.parqueZ
		self:llegar()
	end
end

function Partida:choque(o: Tramo.ObjetoCamino)
	self.aturdido = 1.2
	self.velocidad *= 0.3
	local parte = o.parte
	TweenService:Create(parte, TweenInfo.new(0.8, Enum.EasingStyle.Quad, Enum.EasingDirection.Out), {
		CFrame = parte.CFrame * CFrame.new(self.rng:NextNumber(-25, 25), 25, 30) * CFrame.Angles(2, 3, 1),
		Transparency = 1,
	}):Play()
	task.delay(0.9, function()
		parte:Destroy()
	end)
	local texto = "💥 ¡PUM!"
	if self.dificultad.choquesDuelen and self.masa > 0 then
		local perdida = math.ceil(self.masa * 0.3)
		self.masa -= perdida
		texto ..= ` Se cayeron {perdida} de masa`
		self.sucio = true
	end
	self:flotante(parte.Position + Vector3.new(0, 6, 0), texto, Tema.Colores.Rojo)
	self:efecto({ tipo = "temblor" })
end

function Partida:cogerMoneda(m: Tramo.ObjetoCamino)
	local posicion = m.parte.Position
	m.parte:Destroy()
	for _, j in self.jugadores do
		local perfil = Datos.obtener(j)
		if perfil then
			local valor = math.floor(
				Economia.monedaCamino(perfil, self.puebloId)
					* self.dificultad.recompensa
					* Monetizacion.multiplicador(j)
					* self:bonoAmigos(j)
					* self:bonoTemporada()
			)
			Datos.sumarMonedas(j, valor)
			self.ganado[j] = (self.ganado[j] or 0) + valor
			self:flotante(posicion + Vector3.new(0, 4, 0), "+🪙 " .. Formato.numero(valor), Tema.Colores.Amarillo, j)
		end
		Misiones.sumar(j, "monedaCamino", 1)
	end
	self.sucio = true
end

function Partida:amasar(j: Player)
	if self.fase ~= "viaje" or self:conductor() == j then
		return
	end
	local t = os.clock()
	if t - (self.ultimoAmasar[j] or 0) < 0.07 then
		return
	end
	self.ultimoAmasar[j] = t
	local perfil = Datos.obtener(j)
	self.masa += Mejoras.valor("rodillo", Economia.nivel(perfil, "rodillo"))
	Misiones.sumar(j, "amasar", 1)
	self.sucio = true
end

function Partida:llegar()
	self.fase = "montaje"
	self.velocidad, self.x, self.giro = 0, 0, 0
	self:movimientoCliente(false)
	self:colocar(true)
	self.auto.escape.Enabled = false
	self.avisoConducir.Enabled = false
	self.auto.letreroPiloto.Text = ""
	for _, j in self.jugadores do
		levantar(j)
	end
	-- Fuera del viaje los asientos no atrapan a quien pasa por la cabina.
	self:asientosActivos(false)
	for i, j in self.jugadores do
		permitirSalto(j, true)
		local personaje = j.Character
		if personaje then
			personaje:PivotTo(self:mundo(self.auto.salida * CFrame.new((i - 2.5) * 4, 3, 0) * CFrame.Angles(0, math.pi, 0)))
		end
	end
	for _, aviso in self.avisosTarea do
		aviso.Enabled = true
	end
	local pueblo = Pueblos.porId[self.puebloId]
	self:aviso(`🎉 ¡Llegamos a {pueblo.nombre}! Preparad el puesto para abrir`, Tema.Colores.Lima)
	for _, j in self.jugadores do
		Analitica.paso(j, "llega")
		Analitica.evento(j, "Pueblo_" .. self.puebloId)
	end
	self:efecto({ tipo = "confeti" })
	self.sucio = true
end

-- ===== Montaje =====

function Partida:hacerTarea(j: Player, id: string)
	if partidaDe[j] ~= self or self.fase ~= "montaje" or self.tareas[id] then
		return
	end
	local soporte = self.soportesTarea[id]
	if not soporte or not cerca(j, soporte, 18) then
		return
	end
	self.tareas[id] = true
	self.avisosTarea[id].Enabled = false
	local auto = self.auto
	local rapido = TweenInfo.new(0.6, Enum.EasingStyle.Back, Enum.EasingDirection.Out)
	if id == "ventanilla" then
		TweenService:Create(auto.persiana, rapido, {
			CFrame = auto.persiana.CFrame * CFrame.new(0, 5.5, 0),
			Transparency = 1,
		}):Play()
		auto.persiana.CanCollide = false
	elseif id == "toldo" then
		for i, franja in auto.toldo do
			task.delay(i * 0.08, function()
				TweenService:Create(franja, rapido, { Transparency = 0 }):Play()
			end)
		end
	elseif id == "mesas" then
		auto.mesasPila.Transparency = 1
		self:ponerMesas()
	elseif id == "fogones" then
		auto.fuego.Enabled = true
	elseif id == "cartel" then
		auto.cartelTexto.Text = "¡ABIERTO!"
		auto.cartelTexto.BackgroundColor3 = Tema.Colores.Verde
	end
	local tarea
	for _, t in TAREAS do
		if t.id == id then
			tarea = t
		end
	end
	local personaje = j.Character
	if personaje then
		self:flotante(personaje:GetPivot().Position + Vector3.new(0, 4, 0), "✅ " .. tarea.nombre, Tema.Colores.Lima)
	end
	self.sucio = true

	for _, t in TAREAS do
		if not self.tareas[t.id] then
			return
		end
	end
	self:aviso("🍝 ¡Todo listo! ¡A COCINAR!", Tema.Colores.Amarillo)
	task.delay(1.5, function()
		if self.fase == "montaje" then
			self:iniciarServicio()
		end
	end)
end

function Partida:ponerMesas()
	local extras = Instance.new("Folder")
	extras.Name = "Mesas"
	extras.Parent = self.carpeta
	self.extras = extras
	for i, pos in { Vector3.new(24, 0, -16), Vector3.new(24, 0, -2), Vector3.new(24, 0, 12), Vector3.new(36, 0, -9), Vector3.new(36, 0, 5) } do
		local base = self:mundo(CFrame.new(pos))
		local color = Tema.Arcoiris[(i % #Tema.Arcoiris) + 1]
		Piezas.parte(extras, {
			Name = "Pata",
			Size = Vector3.new(1, 3.5, 1),
			CFrame = base * CFrame.new(0, 2.25, 0),
			Color = Tema.Colores.Blanco,
		})
		Piezas.parte(extras, {
			Name = "Mesa",
			Shape = Enum.PartType.Cylinder,
			Size = Vector3.new(0.6, 7, 7),
			CFrame = base * CFrame.new(0, 4.2, 0) * CFrame.Angles(0, 0, math.pi / 2),
			Color = color,
		})
		Piezas.parte(extras, {
			Name = "Palo",
			Size = Vector3.new(0.4, 7, 0.4),
			CFrame = base * CFrame.new(0, 8, 0),
			Color = Tema.Colores.Blanco,
			CanCollide = false,
		})
		Piezas.parte(extras, {
			Name = "Sombrilla",
			Shape = Enum.PartType.Cylinder,
			Size = Vector3.new(0.8, 10, 10),
			CFrame = base * CFrame.new(0, 11.5, 0) * CFrame.Angles(0, 0, math.pi / 2),
			Color = Tema.Arcoiris[((i + 3) % #Tema.Arcoiris) + 1],
			CanCollide = false,
		})
		for _, dx in { -4.5, 4.5 } do
			Piezas.parte(extras, {
				Name = "Taburete",
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(2.5, 2.5, 2.5),
				CFrame = base * CFrame.new(dx, 1.75, 0) * CFrame.Angles(0, 0, math.pi / 2),
				Color = Tema.Colores.Amarillo,
			})
		end
	end
end

-- ===== Servicio =====

-- Platos por minuto del Ayudante Ñoqui (+4 si alguien del grupo tiene el pase Ayudante VIP).
function Partida:ritmoAyudante(): number
	local ritmo = Mejoras.valor("ayudante", self:mejorNivel("ayudante"))
	for _, j in self.jugadores do
		if Monetizacion.tienePase(j, "ayudanteVIP") then
			return ritmo + 4
		end
	end
	return ritmo
end

function Partida:enHoraPunta(t: number): boolean
	local hp = self.horaPunta
	return hp ~= nil and t >= hp.inicio and t < hp.fin
end

function Partida:tiempoCoccion(): number
	return Config.TIEMPO_COCCION * Mejoras.valor("olla", self:mejorNivel("olla"))
end

function Partida:iniciarServicio()
	self.fase = "servicio"
	local t = ahora()
	self.fin = t + Config.DURACION_SERVICIO
	self.proxCliente = t + 1.5
	local ayudante = self:ritmoAyudante()
	self.proxAyudante = if ayudante > 0 then t + 60 / ayudante else math.huge
	local inicioPunta = t + self.rng:NextNumber(25, Config.DURACION_SERVICIO - Config.DURACION_HORA_PUNTA - 10)
	self.horaPunta = { inicio = inicioPunta, fin = inicioPunta + Config.DURACION_HORA_PUNTA, avisada = false }
	for _, aviso in self.avisosCocina do
		aviso.Enabled = true
	end
	-- El crítico gastronómico visita a quien ya tiene algo de experiencia.
	self.criticoContento = false
	self.proxCritico = math.huge
	for _, j in self.jugadores do
		local perfil = Datos.obtener(j)
		if perfil and perfil.diasCompletados >= 2 then
			self.proxCritico = t + self.rng:NextNumber(30, 70)
			break
		end
	end
	self:calcularRecetas()
	self:efecto({ tipo = "confeti" })
	self.sucio = true
end

function Partida:mostrarMano(j: Player)
	local personaje = j.Character
	if not personaje then
		return
	end
	local viejo = personaje:FindFirstChild("PlatoEnMano")
	if viejo then
		viejo:Destroy()
	end
	local plato = self.mano[j]
	local raiz = personaje:FindFirstChild("HumanoidRootPart") :: BasePart?
	if not plato or not raiz then
		return
	end
	local pasta = Recetas.pastaPorId[plato.pasta]
	local cuenco = Instance.new("Part")
	cuenco.Name = "PlatoEnMano"
	cuenco.Shape = Enum.PartType.Cylinder
	cuenco.Size = Vector3.new(0.8, 2.6, 2.6)
	cuenco.Color = Tema.Colores.Blanco
	cuenco.CanCollide = false
	cuenco.Massless = true
	cuenco.CFrame = raiz.CFrame * CFrame.new(0, 0.4, -1.8) * CFrame.Angles(0, 0, math.pi / 2)
	local contenido = Instance.new("Part")
	contenido.Name = "Contenido"
	contenido.Shape = Enum.PartType.Ball
	contenido.Size = Vector3.new(1.8, 1.8, 1.8)
	contenido.CanCollide = false
	contenido.Massless = true
	contenido.CFrame = raiz.CFrame * CFrame.new(0, 0.9, -1.8)
	if plato.estado == "cruda" then
		contenido.Color = pasta.color:Lerp(Color3.new(1, 1, 1), 0.4)
	elseif plato.estado == "pasada" then
		contenido.Color = Color3.fromRGB(90, 70, 50)
	elseif plato.salsa then
		contenido.Color = Recetas.salsaPorId[plato.salsa].color
	else
		contenido.Color = pasta.color
	end
	contenido.Parent = cuenco
	for _, p in { cuenco, contenido } do
		local s = Instance.new("WeldConstraint")
		s.Part0 = raiz
		s.Part1 = p
		s.Parent = p
	end
	local etiqueta = if plato.estado == "cruda"
		then "cruda"
		elseif plato.estado == "pasada" then "💀 pasada"
		elseif plato.salsa then "✅ " .. Recetas.salsaPorId[plato.salsa].emoji .. (if plato.extra
			then Recetas.extraPorId[plato.extra].emoji
			else "")
		else "cocida"
	Piezas.flotante(cuenco, pasta.emoji .. " " .. etiqueta, 6, 1.6, 3.5)
	cuenco.Parent = personaje
end

function Partida:cogerPasta(j: Player, id: string)
	if not self.recetas[id] then
		self:efecto({ tipo = "aviso", texto = "🔒 Desbloquea esta pasta en la tienda", color = Tema.Colores.Rojo }, j)
		return
	end
	if self.mano[j] then
		self:efecto({ tipo = "aviso", texto = "🙌 ¡Ya tienes las manos ocupadas!", color = Tema.Colores.Naranja }, j)
		return
	end
	self.mano[j] = { pasta = id, estado = "cruda" }
	self:mostrarMano(j)
	self.sucio = true
end

function Partida:usarOlla(j: Player)
	local plato = self.mano[j]
	local t = ahora()
	if plato and plato.estado == "cruda" then
		local capacidad = Mejoras.valor("ollaGrande", self:mejorNivel("ollaGrande"))
		if #self.olla >= capacidad then
			self:efecto({ tipo = "aviso", texto = "🍲 ¡La olla está llena!", color = Tema.Colores.Naranja }, j)
			return
		end
		table.insert(self.olla, { pasta = plato.pasta, inicio = t })
		self.mano[j] = nil
		self:mostrarMano(j)
	elseif not plato then
		local coccion = self:tiempoCoccion()
		local elegido = nil
		for i, e in self.olla do
			if t - e.inicio >= coccion and (not elegido or e.inicio < self.olla[elegido].inicio) then
				elegido = i
			end
		end
		if not elegido then
			self:efecto({ tipo = "aviso", texto = "⏳ Todavía no hay pasta lista", color = Tema.Colores.Naranja }, j)
			return
		end
		local e = table.remove(self.olla, elegido) :: EnOlla
		local pasada = self.dificultad.pastaSePasa and t - e.inicio > coccion * 2.5 + 6
		self.mano[j] = { pasta = e.pasta, estado = if pasada then "pasada" else "cocida" }
		self:mostrarMano(j)
		if pasada then
			self:efecto({ tipo = "aviso", texto = "💀 ¡Se pasó! Tírala a la basura", color = Tema.Colores.Rojo }, j)
		end
	else
		self:efecto({ tipo = "aviso", texto = "🙌 ¡Ya tienes las manos ocupadas!", color = Tema.Colores.Naranja }, j)
	end
	self.sucio = true
end

function Partida:echarSalsa(j: Player, id: string)
	local plato = self.mano[j]
	if not self.recetas[id] then
		self:efecto({ tipo = "aviso", texto = "🔒 Desbloquea esta salsa en la tienda", color = Tema.Colores.Rojo }, j)
	elseif not plato or plato.estado ~= "cocida" then
		self:efecto({ tipo = "aviso", texto = "🍝 Primero necesitas pasta cocida", color = Tema.Colores.Naranja }, j)
	elseif plato.salsa then
		self:efecto({ tipo = "aviso", texto = "Este plato ya tiene salsa", color = Tema.Colores.Naranja }, j)
	else
		plato.salsa = id
		self:mostrarMano(j)
		self.sucio = true
	end
end

function Partida:ponerExtra(j: Player, id: string)
	local plato = self.mano[j]
	if not self.recetas[id] then
		self:efecto({ tipo = "aviso", texto = "🔒 Desbloquea este extra en la tienda", color = Tema.Colores.Rojo }, j)
	elseif not plato or plato.estado ~= "cocida" or not plato.salsa then
		self:efecto({ tipo = "aviso", texto = "🍝 El extra va encima: primero pasta cocida y salsa", color = Tema.Colores.Naranja }, j)
	elseif plato.extra then
		self:efecto({ tipo = "aviso", texto = "Este plato ya tiene un extra", color = Tema.Colores.Naranja }, j)
	else
		plato.extra = id
		self:mostrarMano(j)
		self.sucio = true
	end
end

function Partida:tirar(j: Player)
	if self.mano[j] then
		self.mano[j] = nil
		self:mostrarMano(j)
		self.sucio = true
	end
end

function Partida:pagar(cliente: Clientes.Cliente, factor: number, quien: Player?)
	local fraccion = cliente.restante / cliente.paciencia
	local fresca = false
	if self.masa > 0 then
		self.masa -= 1
		fresca = true
	end
	local extra = factor
		* (if fresca then 1.5 else 1)
		* (1 + math.min(self.combo, 10) * 0.1)
		* (if cliente.vip then Config.PAGO_VIP else 1)
		* (if self:enHoraPunta(ahora()) then 2 else 1)
		* (if cliente.extra then Recetas.extraPorId[cliente.extra].multiplicador else 1)
		* self:bonoTemporada()
	local posicion = cliente.raiz.Position + Vector3.new(0, 7, 0)
	for _, j in self.jugadores do
		local perfil = Datos.obtener(j)
		if perfil then
			local valor = Economia.valorPlato(perfil, cliente.pasta, cliente.salsa, self.puebloId, self.dificultad.recompensa, fraccion, extra)
				* Monetizacion.multiplicador(j)
				* self:bonoAmigos(j)
			Datos.sumarMonedas(j, valor)
			self.ganado[j] = (self.ganado[j] or 0) + valor
			if j == quien then
				perfil.platosServidos += 1
			end
			local texto = "+🪙 " .. Formato.numero(valor) .. (if fresca then " 🥖" else "")
			self:flotante(posicion, texto, Tema.Colores.Amarillo, j)
		end
	end
end

function Partida:despedir(cliente: Clientes.Cliente, emoji: string)
	cliente.estado = "yendose"
	self.puestos[cliente.puesto] = nil
	Clientes.reaccionar(cliente, emoji)
	local salida = self:mundo(CFrame.new(80, 0, self.rng:NextNumber(-30, 30)))
	local tween = Clientes.caminar(cliente, salida, 18)
	tween.Completed:Connect(function()
		cliente.modelo:Destroy()
		local i = table.find(self.clientes, cliente)
		if i then
			table.remove(self.clientes, i)
		end
	end)
end

function Partida:servir(j: Player)
	local plato = self.mano[j]
	if not plato or plato.estado ~= "cocida" or not plato.salsa then
		self:efecto({ tipo = "aviso", texto = "🍝 Necesitas un plato con pasta cocida y salsa", color = Tema.Colores.Naranja }, j)
		return
	end
	-- Primero quien pidió exactamente ese plato (con su extra); si no, alguien que no pidió extra.
	local elegido: Clientes.Cliente? = nil
	local exacto = false
	for _, c in self.clientes do
		if c.estado == "esperando" and c.pasta == plato.pasta and c.salsa == plato.salsa then
			local esExacto = c.extra == plato.extra
			if esExacto or c.extra == nil then
				if
					not elegido
					or (esExacto and not exacto)
					or (esExacto == exacto and c.restante < elegido.restante)
				then
					elegido = c
					exacto = esExacto
				end
			end
		end
	end
	if not elegido then
		local texto = if plato.extra
			then "🤔 Nadie pidió ese plato con " .. Recetas.extraPorId[plato.extra].nombre
			else "🤔 Nadie pidió ese plato"
		self:efecto({ tipo = "aviso", texto = texto, color = Tema.Colores.Naranja }, j)
		return
	end
	self.mano[j] = nil
	self:mostrarMano(j)
	self.servidos += 1
	self.combo += 1
	self.mejorCombo = math.max(self.mejorCombo, self.combo)
	self:pagar(elegido, 1, j)
	Analitica.paso(j, "plato")
	if elegido.critico then
		self.criticoContento = true
		self:aviso("🧐 El crítico dice: «¡Magnífico!» ¡Bono al final del día!", Tema.Colores.Morado)
		self:efecto({ tipo = "confeti" })
	end
	for _, jj in self.jugadores do
		local perfil = Datos.obtener(jj)
		if perfil then
			perfil.mejorCombo = math.max(perfil.mejorCombo, self.combo)
		end
		Misiones.sumar(jj, "servir", 1)
		Misiones.sumar(jj, "salsa", 1, elegido.salsa)
		Misiones.sumar(jj, "combo", self.combo)
		if elegido.vip then
			Misiones.sumar(jj, "vip", 1)
		end
		Insignias.revisar(jj)
	end
	self:efecto({ tipo = "sonido", nombre = "servir" })
	if self.combo >= 3 then
		self:aviso(`🔥 ¡COMBO x{self.combo}!`, Tema.Colores.Rosa)
	end
	self:despedir(elegido, "😍")
	self.sucio = true
end

function Partida:nuevoCliente(t: number, critico: boolean?): boolean
	local puesto = nil
	for i = 1, #self.auto.puestosCola do
		if not self.puestos[i] then
			puesto = i
			break
		end
	end
	if not puesto then
		return false
	end
	local pastas, salsas, extras = {}, {}, {}
	for _, p in Recetas.pastas do
		if self.recetas[p.id] then
			table.insert(pastas, p.id)
		end
	end
	for _, s in Recetas.salsas do
		if self.recetas[s.id] then
			table.insert(salsas, s.id)
		end
	end
	local paciencia = Config.PACIENCIA_BASE
		* Mejoras.valor("musica", self:mejorNivel("musica"))
		* self.dificultad.paciencia
	for _, e in Recetas.extras do
		if self.recetas[e.id] then
			table.insert(extras, e.id)
		end
	end
	local inicio = self:mundo(CFrame.new(75, 0, self.rng:NextNumber(-25, 25)))
	local vip = not critico and self.rng:NextNumber() < Config.PROB_VIP
	if vip then
		paciencia *= 0.7
	elseif critico then
		paciencia *= 0.6
	end
	local extraId = nil
	if #extras > 0 and (critico or self.rng:NextNumber() < 0.35) then
		extraId = extras[self.rng:NextInteger(1, #extras)]
	end
	local cliente = Clientes.crear(
		self.carpeta,
		inicio,
		pastas[self.rng:NextInteger(1, #pastas)],
		salsas[self.rng:NextInteger(1, #salsas)],
		puesto,
		paciencia,
		if critico then "critico" elseif vip then "vip" else nil,
		extraId
	)
	if vip then
		self:aviso("👑 ¡Llega un cliente VIP! Paga ×5", Tema.Colores.Amarillo)
	elseif critico then
		self:aviso("🧐 ¡Llega el CRÍTICO gastronómico! Sírvele rápido y bien", Tema.Colores.Morado)
		self:efecto({ tipo = "sonido", nombre = "evento" })
	end
	self.puestos[puesto] = true
	table.insert(self.clientes, cliente)
	local tween = Clientes.caminar(cliente, self:mundo(self.auto.puestosCola[puesto]))
	tween.Completed:Connect(function()
		if cliente.estado == "llegando" then
			cliente.estado = "esperando"
			cliente.raiz.CFrame = self:mundo(self.auto.puestosCola[puesto]) * CFrame.new(0, 2.6, 0)
		end
	end)
	return true
end

function Partida:pasoServicio(dt: number, t: number)
	if t >= self.fin then
		self:terminarServicio()
		return
	end
	if t >= self.proxCliente then
		local intervalo = Config.INTERVALO_CLIENTES
			* Mejoras.valor("cartel", self:mejorNivel("cartel"))
			/ self.dificultad.clientes
			/ (1 + 0.4 * (#self.jugadores - 1))
			/ (if self:enHoraPunta(t) then 2 else 1)
		self.proxCliente = t + intervalo * self.rng:NextNumber(0.7, 1.3)
		self:nuevoCliente(t)
	end
	if t >= self.proxCritico and t < self.fin - 15 then
		if self:nuevoCliente(t, true) then
			self.proxCritico = math.huge
		else
			self.proxCritico = t + 3 -- cola llena: lo intenta en un momento
		end
	end
	local hp = self.horaPunta
	if hp and not hp.avisada and t >= hp.inicio then
		hp.avisada = true
		self.proxCliente = t
		self:aviso("⚡ ¡HORA PUNTA! Llegan más clientes y todo paga ×2", Tema.Colores.Naranja)
		self:efecto({ tipo = "sonido", nombre = "evento" })
		self.sucio = true
	end
	if t >= self.proxAyudante then
		local ayudante = self:ritmoAyudante()
		self.proxAyudante = t + 60 / math.max(ayudante, 0.01)
		for _, c in self.clientes do
			if c.estado == "esperando" and not c.critico then
				self:pagar(c, 0.6, nil)
				self.servidos += 1
				self:aviso("🤖 ¡El Ayudante Ñoqui sirvió un plato!", Tema.Colores.Turquesa)
				self:despedir(c, "🤖")
				break
			end
		end
	end
	for _, c in table.clone(self.clientes) do
		if c.estado == "esperando" then
			c.restante -= dt
			Clientes.actualizarBarra(c)
			if c.restante <= 0 then
				self.enfadados += 1
				if self.combo >= 3 then
					self:aviso("💔 ¡Se rompió el combo!", Tema.Colores.Rojo)
				end
				self.combo = 0
				if c.critico then
					self:aviso("🧐 El crítico se fue enfadado... ¡La próxima vez!", Tema.Colores.Rojo)
				end
				self:despedir(c, "😡")
				self.sucio = true
			end
		end
	end
	-- Cartel de la olla
	local coccion = self:tiempoCoccion()
	local partes = {}
	for _, e in self.olla do
		local pasta = Recetas.pastaPorId[e.pasta]
		local pasado = t - e.inicio
		local estado = if pasado < coccion
			then "⏳" .. math.ceil(coccion - pasado)
			elseif self.dificultad.pastaSePasa and pasado > coccion * 2.5 + 6 then "💀"
			else "✅"
		table.insert(partes, pasta.emoji .. estado)
	end
	if self.auto.vapor then
		self.auto.vapor.Enabled = #self.olla > 0
	end
	local capacidad = Mejoras.valor("ollaGrande", self:mejorNivel("ollaGrande"))
	self.auto.ollaTexto.Text = if #partes == 0
		then `🍲 vacía (0/{capacidad})`
		else table.concat(partes, "  ")
end

function Partida:terminarServicio()
	self.fase = "resumen"
	for _, aviso in self.avisosCocina do
		aviso.Enabled = false
	end
	for _, c in table.clone(self.clientes) do
		if c.estado ~= "yendose" then
			self:despedir(c, "👋")
		end
	end
	for _, j in self.jugadores do
		self.mano[j] = nil
		self:mostrarMano(j)
	end
	self.olla = {}
	self.horaPunta = nil
	if self.auto.vapor then
		self.auto.vapor.Enabled = false
	end
	for _, j in self.jugadores do
		local perfil = Datos.obtener(j)
		if perfil then
			perfil.diasCompletados += 1
		end
		Misiones.sumar(j, "dia", 1)
		if #self.jugadores > 1 then
			Misiones.sumar(j, "amigos", 1)
		end
		Insignias.revisar(j)
	end
	local total = self.servidos + self.enfadados
	local estrellas = 0
	if self.servidos > 0 then
		local ratio = self.servidos / total
		estrellas = if ratio >= 0.9 then 3 elseif ratio >= 0.6 then 2 else 1
	end
	-- Bono del crítico: +50 % de lo ganado hoy
	if self.criticoContento then
		for _, j in self.jugadores do
			local bono = math.floor((self.ganado[j] or 0) * 0.5)
			if bono > 0 then
				Datos.sumarMonedas(j, bono)
				self.ganado[j] += bono
			end
			local perfil = Datos.obtener(j)
			if perfil then
				perfil.criticosContentos += 1
			end
		end
	end
	-- Sellos de la Gran Gira: un día de 3 estrellas en cada pueblo
	self.sellosNuevos = {}
	if estrellas == 3 then
		for _, j in self.jugadores do
			local perfil = Datos.obtener(j)
			if perfil and not perfil.sellos[self.puebloId] then
				perfil.sellos[self.puebloId] = true
				self.sellosNuevos[j] = true
			end
		end
	end
	-- Bono por un día perfecto
	if estrellas == 3 then
		for _, j in self.jugadores do
			local bono = math.floor((self.ganado[j] or 0) * 0.2)
			if bono > 0 then
				Datos.sumarMonedas(j, bono)
				self.ganado[j] += bono
			end
		end
	end
	self.resumen = {
		servidos = self.servidos,
		enfadados = self.enfadados,
		mejorCombo = self.mejorCombo,
		estrellas = estrellas,
		critico = self.criticoContento,
	}
	for _, j in self.jugadores do
		local perfil = Datos.obtener(j)
		Analitica.paso(j, "dia")
		if perfil then
			Analitica.monedas(j, true, self.ganado[j] or 0, perfil.monedas, "Servicio", self.puebloId)
		end
		Insignias.revisar(j)
	end
	self.fin = ahora() + Config.ESPERA_RESUMEN
	self:aviso("🌙 ¡Se acabó el servicio!", Tema.Colores.Morado)
	if estrellas == 3 then
		self:efecto({ tipo = "confeti" })
	end
	self.sucio = true
end

function Partida:pasoResumen(t: number)
	if t >= self.fin then
		self:iniciarViaje(self.puebloId)
	end
end

-- ===== Jugadores =====

function Partida:estadoPara(j: Player)
	local tareas = {}
	for _, t in TAREAS do
		table.insert(tareas, { id = t.id, nombre = t.nombre, emoji = t.emoji, hecha = self.tareas[t.id] == true })
	end
	local nombres = {}
	for _, jj in self.jugadores do
		table.insert(nombres, jj.DisplayName)
	end
	local pedidos = {}
	for _, c in self.clientes do
		if c.estado == "esperando" then
			table.insert(pedidos, {
				pasta = c.pasta,
				salsa = c.salsa,
				extra = c.extra,
				vip = c.vip,
				critico = c.critico,
				resto = c.restante / c.paciencia,
			})
		end
	end
	local olla = {}
	local coccion = self:tiempoCoccion()
	local t = ahora()
	for _, e in self.olla do
		table.insert(olla, { pasta = e.pasta, lista = t - e.inicio >= coccion })
	end
	local conductor = self:conductor()
	local progreso = 1
	if self.fase == "viaje" and self.tramo then
		progreso = math.clamp((self.z - self.zInicioTramo) / (self.tramo.parqueZ - self.zInicioTramo), 0, 1)
	end
	return {
		fase = self.fase,
		pueblo = self.puebloId,
		dificultad = self.dificultad.id,
		esAnfitrion = j == self.anfitrion,
		anfitrion = self.anfitrion.DisplayName,
		jugadores = nombres,
		solo = #self.jugadores == 1,
		masa = self.masa,
		combo = self.combo,
		servidos = self.servidos,
		enfadados = self.enfadados,
		ganado = self.ganado[j] or 0,
		progreso = progreso,
		conductor = if conductor then conductor.DisplayName else nil,
		eresConductor = conductor == j,
		tareas = tareas,
		fin = self.fin,
		resumen = self.resumen,
		pueblos = self:pueblosDisponibles(),
		mano = self.mano[j],
		slot = self.slot,
		pedidos = pedidos,
		horaPunta = self:enHoraPunta(ahora()),
		turbo = self.turbo > 0,
		bonoAmigos = self:bonoAmigos(j),
		olla = olla,
		selloNuevo = self.sellosNuevos[j] == true,
		temporada = (Temporadas.activa(os.time()) or {} :: any).id,
	}
end

function Partida:enviarEstado()
	for _, j in self.jugadores do
		eventoEstado:FireClient(j, self:estadoPara(j))
	end
end

function Partida:reaparecer(j: Player)
	local personaje = j.Character
	if not personaje then
		return
	end
	personaje:WaitForChild("HumanoidRootPart", 5)
	if partidaDe[j] ~= self then
		return
	end
	if self.fase == "viaje" then
		permitirSalto(j, false)
		local asiento = self:asientoLibre()
		if asiento then
			self:sentar(j, asiento)
		end
	else
		personaje:PivotTo(self:mundo(self.auto.salida * CFrame.new(0, 3, 0) * CFrame.Angles(0, math.pi, 0)))
	end
	self.mano[j] = nil
	self.sucio = true
end

function Partida:quitar(j: Player, alLobby: boolean)
	local i = table.find(self.jugadores, j)
	if not i then
		return
	end
	table.remove(self.jugadores, i)
	partidaDe[j] = nil
	self.mano[j] = nil
	self.entradas[j] = nil
	self.ultimaAccion[j] = nil
	self.sellosNuevos[j] = nil
	self.ganado[j] = nil
	self.amigos[j] = nil
	if alLobby and j.Parent then
		levantar(j)
		permitirSalto(j, true)
		local personaje = j.Character
		if personaje then
			local viejo = personaje:FindFirstChild("PlatoEnMano")
			if viejo then
				viejo:Destroy()
			end
			personaje:PivotTo(Lobby.SPAWN * CFrame.new(math.random(-8, 8), 0, math.random(-8, 8)))
		end
		eventoEstado:FireClient(j, nil)
		if Partida.alVolverAlLobby then
			Partida.alVolverAlLobby(j)
		end
	end
	if #self.jugadores == 0 then
		self:destruir()
		return
	end
	if self.anfitrion == j then
		self.anfitrion = self.jugadores[1]
		self:aviso(`👑 Ahora {self.anfitrion.DisplayName} es quien elige el destino`)
	end
	if #self.jugadores == 1 and self.fase == "viaje" then
		self.auto.letreroPiloto.Text = "🤖 Piloto automático"
	end
	self.sucio = true
end

function Partida:destruir()
	partidas[self.slot] = nil
	for _, j in self.jugadores do
		partidaDe[j] = nil
	end
	self.jugadores = {}
	self.carpeta:Destroy()
end

function Partida:paso(dt: number)
	local t = ahora()
	if self.fase == "viaje" then
		self:pasoViaje(dt, t)
	elseif self.fase == "servicio" then
		self:pasoServicio(dt, t)
	elseif self.fase == "resumen" then
		self:pasoResumen(t)
	end
	if partidas[self.slot] ~= self then
		return
	end
	if self.sucio or t >= self.proxEnvio then
		self.sucio = false
		self.proxEnvio = t + (if self.fase == "viaje" then 0.25 else 1)
		self:enviarEstado()
	end
end

-- ===== Arranque =====

function Partida.iniciar()
	RunService.Heartbeat:Connect(function(dt)
		for _, p in table.clone(partidas) do
			local ok, err = pcall(p.paso, p, dt)
			if not ok then
				warn("[Partida] Error en el paso:", err)
			end
		end
	end)

	eventoConducir.OnServerEvent:Connect(function(j, volante, acelerador)
		local p = partidaDe[j]
		if not p or type(volante) ~= "number" or type(acelerador) ~= "number" then
			return
		end
		if volante ~= volante or acelerador ~= acelerador then
			return
		end
		p.entradas[j] = { s = math.clamp(volante, -1, 1), t = math.clamp(acelerador, -1, 1) }
	end)

	eventoAmasar.OnServerEvent:Connect(function(j)
		local p = partidaDe[j]
		if p then
			p:amasar(j)
		end
	end)

	funcionAccion.OnServerInvoke = function(j, accion, argumento)
		local p = partidaDe[j]
		if not p then
			return false, "No estás en una partida"
		end
		if accion == "salir" then
			p:quitar(j, true)
			return true, "👋 ¡Hasta pronto!"
		elseif accion == "conducir" then
			if p:tomarVolante(j) then
				return true, nil
			end
			return false, "Ahora no se puede conducir"
		elseif accion == "dejarVolante" then
			if p:conductor() == j then
				local asiento = p:asientoLibre()
				if asiento then
					p:sentar(j, asiento)
					p.sucio = true
					return true, "Dejaste el volante"
				end
			end
			return false, "No puedes dejar el volante ahora"
		elseif accion == "viajar" then
			if j ~= p.anfitrion then
				return false, "Solo el anfitrión elige el destino"
			end
			if p.fase ~= "resumen" then
				return false, "Primero termina el servicio"
			end
			if type(argumento) ~= "string" or not table.find(p:pueblosDisponibles(), argumento) then
				return false, "Ese pueblo no está desbloqueado"
			end
			p:iniciarViaje(argumento)
			return true, "🚐 ¡En marcha!"
		elseif accion == "lobby" then
			if j ~= p.anfitrion then
				return false, "Solo el anfitrión puede llevar a todos al lobby"
			end
			for _, jj in table.clone(p.jugadores) do
				p:quitar(jj, true)
			end
			return true, "🏠 De vuelta al lobby"
		end
		return false, "Acción desconocida"
	end

	local function vigilar(j: Player)
		j.CharacterAdded:Connect(function()
			local p = partidaDe[j]
			if p then
				task.defer(p.reaparecer, p, j)
			end
		end)
	end
	Players.PlayerAdded:Connect(vigilar)
	for _, j in Players:GetPlayers() do
		vigilar(j)
	end
	Players.PlayerRemoving:Connect(function(j)
		local p = partidaDe[j]
		if p then
			p:quitar(j, false)
		end
	end)
end

return Partida
